package oca.servidor;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.concurrent.Semaphore;

import oca.comun.EstadoJugador;
import oca.comun.Mensaje;
import oca.comun.TipoMensaje;
import oca.comun.UtilidadesIO;

public class ManejadorCliente implements Runnable {
    private static final int TIMEOUT_TURNO_MS = 60000;

    private final Socket socket;
    private final ServidorOca servidor;
    private final Semaphore semaforoConexiones;
    private PartidaOca partida;
    private ObjectOutputStream oos;
    private ObjectInputStream ois;
    private EstadoJugador estadoJugador;

    public ManejadorCliente(Socket socket, ServidorOca servidor, Semaphore semaforoConexiones) {
        this.socket = socket;
        this.servidor = servidor;
        this.semaforoConexiones = semaforoConexiones;
    }

    public EstadoJugador getEstadoJugador() {
        return estadoJugador;
    }

    public void setEstadoJugador(EstadoJugador estadoJugador) {
        this.estadoJugador = estadoJugador;
    }

    public synchronized void enviarMensaje(Mensaje mensaje) {
        if (oos == null) {
            return;
        }
        try {
            oos.reset();
            oos.writeObject(mensaje);
            oos.flush();
        } catch (IOException e) {
           
        }
    }

    @Override
    public void run() {
        try {
            socket.setTcpNoDelay(true);
            socket.setKeepAlive(true);
            socket.setSoTimeout(TIMEOUT_TURNO_MS);

            oos = new ObjectOutputStream(socket.getOutputStream());
            oos.flush();
            ois = new ObjectInputStream(socket.getInputStream());

            Mensaje msgInicial = (Mensaje) ois.readObject();
            if (msgInicial == null || msgInicial.getTipo() != TipoMensaje.LOGIN) {
                enviarMensaje(new Mensaje(TipoMensaje.ERROR, "Se esperaba un mensaje de LOGIN."));
                return;
            }

            this.partida = servidor.asignarClienteAPartida(this, msgInicial.getContenido());
            if (this.partida == null) {
                enviarMensaje(new Mensaje(TipoMensaje.ERROR, "No se pudo asignar una sala disponible en el servidor."));
                return;
            }

            Thread.currentThread().setName("Hilo-Sala" + partida.getNumeroSala() + "-" + estadoJugador.getNombre());

            while (!partida.isFinalizada() && !Thread.currentThread().isInterrupted()) {
                try {
                    Mensaje peticion = (Mensaje) ois.readObject();
                    if (peticion == null) {
                        break;
                    }
                    if (peticion.getTipo() == TipoMensaje.TIRAR_DADO) {
                        partida.procesarTirada(this);
                    } else if (peticion.getTipo() == TipoMensaje.DESCONEXION) {
                        break;
                    }
                } catch (SocketTimeoutException ste) {
                    partida.gestionarTimeoutTurno(this);
                }
            }
        } catch (IOException e) {
          
        } catch (ClassNotFoundException cnfe) {
            cnfe.printStackTrace();
        } finally {
            if (partida != null) {
                partida.manejarDesconexion(this);
            }
            if (semaforoConexiones != null) {
                semaforoConexiones.release();
            }
            UtilidadesIO.cerrar(ois);
            UtilidadesIO.cerrar(oos);
            UtilidadesIO.cerrar(socket);
        }
    }
}
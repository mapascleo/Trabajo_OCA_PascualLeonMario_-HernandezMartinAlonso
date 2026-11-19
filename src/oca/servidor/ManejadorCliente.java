package es.unirioja.sdis.oca.servidor;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

import es.unirioja.sdis.oca.comun.EstadoJugador;
import es.unirioja.sdis.oca.comun.Mensaje;
import es.unirioja.sdis.oca.comun.TipoMensaje;
import es.unirioja.sdis.oca.comun.UtilidadesIO;

public class ManejadorCliente implements Runnable {

    private final Socket socket;
    private final PartidaOca partida;
    private ObjectOutputStream oos;
    private ObjectInputStream ois;
    private EstadoJugador estadoJugador;

    public ManejadorCliente(Socket socket, PartidaOca partida) {
        this.socket = socket;
        this.partida = partida;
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

           
            oos = new ObjectOutputStream(socket.getOutputStream());
            oos.flush();
            ois = new ObjectInputStream(socket.getInputStream());

            Mensaje msgInicial = (Mensaje) ois.readObject();
            if (msgInicial.getTipo() != TipoMensaje.LOGIN) {
                enviarMensaje(new Mensaje(TipoMensaje.ERROR, "Se esperaba LOGIN."));
                return;
            }

            if (!partida.registrarJugador(this, msgInicial.getContenido())) {
                enviarMensaje(new Mensaje(TipoMensaje.ERROR, "La partida ya está llena o en curso."));
                return;
            }

            Thread.currentThread().setName("Hilo-Jugador-" + estadoJugador.getNombre());

            while (!partida.isFinalizada() && !Thread.currentThread().isInterrupted()) {
                Mensaje peticion = (Mensaje) ois.readObject();
                if (peticion == null) {
                    break;
                }
                if (peticion.getTipo() == TipoMensaje.TIRAR_DADO) {
                    partida.procesarTirada(this);
                } else if (peticion.getTipo() == TipoMensaje.DESCONEXION) {
                    break;
                }
            }
        } catch (EOFException | IOException e) {
           
        } catch (ClassNotFoundException cnfe) {
            cnfe.printStackTrace();
        } finally {
            UtilidadesIO.cerrar(ois);
            UtilidadesIO.cerrar(oos);
            UtilidadesIO.cerrar(socket);
        }
    }
}
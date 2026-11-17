package es.unirioja.sdis.oca.servidor;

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

    public void enviarMensaje(Mensaje mensaje) {
        if (oos == null) {
            return;
        }
        try {
            
            oos.writeObject(mensaje);
            oos.flush();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @Override
    public void run() {
        try {
            
            ois = new ObjectInputStream(socket.getInputStream());
            oos = new ObjectOutputStream(socket.getOutputStream());
            oos.flush();

            Mensaje msgInicial = (Mensaje) ois.readObject();
            if (msgInicial.getTipo() == TipoMensaje.LOGIN) {
                partida.registrarJugador(this, msgInicial.getContenido());
            }

            while (!partida.isFinalizada()) {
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
        } catch (Exception e) {
            System.out.println("[SERVIDOR] Cliente desconectado: " + e.getMessage());
        } finally {
            UtilidadesIO.cerrar(ois);
            UtilidadesIO.cerrar(oos);
            UtilidadesIO.cerrar(socket);
        }
    }
}
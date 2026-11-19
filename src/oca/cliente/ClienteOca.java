package es.unirioja.sdis.oca.cliente;

import java.io.BufferedReader;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.util.List;

import es.unirioja.sdis.oca.comun.EstadoJugador;
import es.unirioja.sdis.oca.comun.Mensaje;
import es.unirioja.sdis.oca.comun.TipoMensaje;
import es.unirioja.sdis.oca.comun.UtilidadesIO;

public class ClienteOca {

  
    private volatile boolean partidaActiva = true;
    private volatile boolean esMiTurno = false;

    private Socket socket;
    private ObjectOutputStream oos;
    private ObjectInputStream ois;
    private Thread hiloReceptor;

    public static void main(String[] args) {
        new ClienteOca().ejecutarCliente();
    }

    public void ejecutarCliente() {
        BufferedReader teclado = null;
        try {
            teclado = new BufferedReader(new InputStreamReader(System.in, "UTF-8"));

            System.out.println("==============================================================");
            System.out.println("      CLIENTE DEL JUEGO DE LA OCA - SISTEMAS DISTRIBUIDOS     ");
            System.out.println("==============================================================");

            System.out.print("Introduce la dirección IP del servidor [ENTER para 127.0.0.1]: ");
            String host = teclado.readLine();
            if (host == null || host.trim().isEmpty()) {
                host = "127.0.0.1";
            } else {
                host = host.trim();
            }

            System.out.print("Introduce tu nombre de jugador: ");
            String nombreJugador = teclado.readLine();
            if (nombreJugador == null || nombreJugador.trim().isEmpty()) {
                nombreJugador = "Jugador";
            }

            socket = new Socket(host, 5555);
            socket.setTcpNoDelay(true);
            socket.setKeepAlive(true);

          
            oos = new ObjectOutputStream(socket.getOutputStream());
            oos.flush();
            ois = new ObjectInputStream(socket.getInputStream());

            enviarAlServidor(new Mensaje(TipoMensaje.LOGIN, nombreJugador.trim()));

            hiloReceptor = new Thread(new ReceptorMensajes(), "Hilo-Receptor-Cliente");
            hiloReceptor.setDaemon(true);
            hiloReceptor.start();

            while (partidaActiva && !Thread.currentThread().isInterrupted()) {
                String linea = teclado.readLine();
                if (!partidaActiva || linea == null) {
                    break;
                }

                if (linea.trim().equalsIgnoreCase("SALIR")) {
                    enviarAlServidor(new Mensaje(TipoMensaje.DESCONEXION, "El jugador ha decidido salir."));
                    partidaActiva = false;
                    break;
                }

                if (esMiTurno) {
                    esMiTurno = false;
                    enviarAlServidor(new Mensaje(TipoMensaje.TIRAR_DADO, "Lanzar dado"));
                } else {
                    System.out.println("[AVISO] Aún no es tu turno. Espera la indicación del servidor (o escribe SALIR).");
                }
            }
        } catch (IOException e) {
            System.out.println("[CLIENTE] No se pudo conectar o se perdió la conexión con el servidor: " + e.getMessage());
        } finally {
            partidaActiva = false;
            if (hiloReceptor != null) {
                hiloReceptor.interrupt();
            }
            UtilidadesIO.cerrar(ois);
            UtilidadesIO.cerrar(oos);
            UtilidadesIO.cerrar(socket);
            UtilidadesIO.cerrar(teclado);
            System.out.println("[CLIENTE] Conexión cerrada. ¡Hasta pronto!");
        }
    }

    private synchronized void enviarAlServidor(Mensaje mensaje) {
        if (oos == null) {
            return;
        }
        try {
            oos.reset();
            oos.writeObject(mensaje);
            oos.flush();
        } catch (IOException e) {
            partidaActiva = false;
        }
    }

    private class ReceptorMensajes implements Runnable {
        @Override
        public void run() {
            try {
                while (partidaActiva && !Thread.currentThread().isInterrupted()) {
                    Mensaje msg = (Mensaje) ois.readObject();
                    if (msg == null) {
                        break;
                    }

                    switch (msg.getTipo()) {
                        case BIENVENIDA:
                            System.out.println("\n[SERVIDOR] " + msg.getContenido());
                            break;
                        case ESTADO_PARTIDA:
                        case RESULTADO_TIRADA:
                            mostrarTableroYEstado(msg.getContenido(), msg.getEstadoJugadores());
                            break;
                        case TU_TURNO:
                            esMiTurno = true;
                            System.out.println("\n**************************************************************");
                            System.out.println("  " + msg.getContenido());
                            System.out.println("**************************************************************");
                            break;
                        case ERROR:
                            System.out.println("[ERROR] " + msg.getContenido());
                            break;
                        case FIN_PARTIDA:
                            mostrarTableroYEstado(msg.getContenido(), msg.getEstadoJugadores());
                            partidaActiva = false;
                            System.out.println("\nPulsa ENTER para cerrar el cliente...");
                            break;
                        default:
                            System.out.println(msg.getContenido());
                            break;
                    }
                }
            } catch (EOFException eof) {
                if (partidaActiva) {
                    System.out.println("\n[CLIENTE] El servidor ha cerrado la conexión.");
                }
            } catch (IOException ioe) {
                if (partidaActiva) {
                    System.out.println("\n[CLIENTE] Conexión finalizada con el servidor.");
                }
            } catch (ClassNotFoundException cnfe) {
                cnfe.printStackTrace();
            } finally {
                partidaActiva = false;
            }
        }

        private void mostrarTableroYEstado(String textoEvento, List<EstadoJugador> jugadores) {
            System.out.println("\n--------------------------------------------------------------");
            System.out.println(textoEvento);
            if (jugadores != null && !jugadores.isEmpty()) {
                System.out.println("--- ESTADO ACTUAL DEL TABLERO ---");
                for (EstadoJugador ej : jugadores) {
                    System.out.println("  " + ej.toString());
                }
            }
            System.out.println("--------------------------------------------------------------");
        }
    }
}
package oca.servidor;

import java.io.BufferedReader;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.ObjectOutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

import oca.comun.Mensaje;
import oca.comun.TipoMensaje;
import oca.comun.UtilidadesIO;

public class ServidorOca {

	public static final int PUERTO_SERVIDOR = 5555;
    public static final int MAX_JUGADORES = 4;

    public static void main(String[] args) {
        BufferedReader teclado = null;
        ServerSocket serverSocket = null;
        ExecutorService pool = null;

        try {
            teclado = new BufferedReader(new InputStreamReader(System.in, "UTF-8"));

            System.out.println("==============================================================");
            System.out.println("     SERVIDOR DEL JUEGO DE LA OCA - SISTEMAS DISTRIBUIDOS     ");
            System.out.println("==============================================================");

          
            System.out.println("Puerto TCP del servicio: " + PUERTO_SERVIDOR);
            System.out.println("--------------------------------------------------------------");

            System.out.print("¿Deseas consultar el historial de partidas XML antes de empezar? (S/N): ");
            String verXML = teclado.readLine();
            if (verXML != null && verXML.trim().equalsIgnoreCase("S")) {
                GestorXMLPartida.mostrarResumenPartidasGuardadas();
            }

            int numJugadores = MAX_JUGADORES;
            while (true) {
                System.out.print("Introduce el número de jugadores para la partida (2 a 4) [por defecto 4]: ");
                String lineaNum = teclado.readLine();
                if (lineaNum == null || lineaNum.trim().isEmpty()) {
                    numJugadores = MAX_JUGADORES;
                    break;
                }
                try {
                    int valor = Integer.parseInt(lineaNum.trim());
                    if (valor >= 2 && valor <= MAX_JUGADORES) {
                        numJugadores = valor;
                        break;
                    }
                } catch (NumberFormatException nfe) {
                    // Volver a pedir
                }
                System.out.println("Por favor, introduce un número válido entre 2 y 4.");
            }

            PartidaOca partida = new PartidaOca(numJugadores);
            Semaphore semaforoConexiones = new Semaphore(numJugadores);
            pool = Executors.newFixedThreadPool(numJugadores);
            serverSocket = new ServerSocket(PUERTO_SERVIDOR);

            System.out.println("\n[SERVIDOR] Escuchando conexiones en el puerto " + PUERTO_SERVIDOR
                    + ". Esperando a " + numJugadores + " jugadores...");

            while (partida.getBarreraInicio().getCount() > 0) {
                Socket socketCliente = serverSocket.accept();
                if (semaforoConexiones.tryAcquire()) {
                    System.out.println("[SERVIDOR] Conexión aceptada desde "
                            + socketCliente.getInetAddress().getHostAddress() + ":" + socketCliente.getPort()
                            + " (Permisos restantes en Semaphore: " + semaforoConexiones.availablePermits() + ")");
                    pool.execute(new ManejadorCliente(socketCliente, partida, semaforoConexiones));
                    Thread.sleep(150);
                } else {
                    rechazarConexionExtra(socketCliente);
                }
            }

            System.out.println("[SERVIDOR] Esperando confirmación de registro (LOGIN) de todos los clientes...");
            partida.getBarreraInicio().await();

            partida.iniciarPartida();

            pool.shutdown();
            while (!pool.awaitTermination(2, TimeUnit.SECONDS)) {
                if (partida.isFinalizada()) {
                    break;
                }
            }

            System.out.println("\n[SERVIDOR] La partida ha concluido. Mostrando auditoría XML recién generada:");
            GestorXMLPartida.mostrarResumenPartidasGuardadas();

        } catch (IOException e) {
            e.printStackTrace();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            if (pool != null) {
                pool.shutdownNow();
            }
            UtilidadesIO.cerrar(serverSocket);
            UtilidadesIO.cerrar(teclado);
            System.out.println("[SERVIDOR] Recursos liberados y servidor finalizado correctamente.");
        }
    }

    private static void rechazarConexionExtra(Socket socketExtra) {
        ObjectOutputStream oos = null;
        try {
            oos = new ObjectOutputStream(socketExtra.getOutputStream());
            oos.writeObject(new Mensaje(TipoMensaje.ERROR,
                    "Servidor completo: límite de jugadores alcanzado (Semaphore sin permisos)."));
            oos.flush();
        } catch (IOException e) {
            // Ignorar
        } finally {
            UtilidadesIO.cerrar(oos);
            UtilidadesIO.cerrar(socketExtra);
        }
    }
}
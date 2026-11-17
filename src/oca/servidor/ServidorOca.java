package es.unirioja.sdis.oca.servidor;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import es.unirioja.sdis.oca.comun.UtilidadesIO;

public class ServidorOca {

    public static final int PUERTO_SERVIDOR = 5555;
    public static final int MAX_JUGADORES = 4;

    public static void main(String[] args) {
        BufferedReader teclado = null;
        ServerSocket serverSocket = null;
        ExecutorService pool = null;

        try {
            teclado = new BufferedReader(new InputStreamReader(System.in, "UTF-8"));
            InetAddress localHost = InetAddress.getLocalHost();
            System.out.println("=== SERVIDOR JUEGO DE LA OCA (" + localHost.getHostAddress() + ":" + PUERTO_SERVIDOR + ") ===");

            System.out.print("Número de jugadores (2-4) [4]: ");
            String linea = teclado.readLine();
            int numJugadores = (linea == null || linea.trim().isEmpty()) ? MAX_JUGADORES : Integer.parseInt(linea.trim());

            PartidaOca partida = new PartidaOca(numJugadores);
            pool = Executors.newFixedThreadPool(numJugadores);
            serverSocket = new ServerSocket(PUERTO_SERVIDOR);

            System.out.println("Esperando a " + numJugadores + " jugadores...");
            for (int i = 0; i < numJugadores; i++) {
                Socket socketCliente = serverSocket.accept();
                pool.execute(new ManejadorCliente(socketCliente, partida));
            }

            partida.getBarreraInicio().await();
            partida.iniciarPartida();

            pool.shutdown();
            while (!pool.awaitTermination(2, TimeUnit.SECONDS)) {
                if (partida.isFinalizada()) {
                    break;
                }
            }
        } catch (IOException | InterruptedException e) {
            e.printStackTrace();
        } finally {
            if (pool != null) {
                pool.shutdownNow();
            }
            UtilidadesIO.cerrar(serverSocket);
            UtilidadesIO.cerrar(teclado);
        }
    }
}
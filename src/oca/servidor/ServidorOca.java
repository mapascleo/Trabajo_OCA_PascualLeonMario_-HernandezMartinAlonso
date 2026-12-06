package oca.servidor;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.ObjectOutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;

import oca.comun.Mensaje;
import oca.comun.TipoMensaje;
import oca.comun.UtilidadesIO;

public class ServidorOca {

    public static final int PUERTO_SERVIDOR = 5555;
    public static final int MAX_JUGADORES_POR_PARTIDA = 4;
    public static final int MAX_PARTIDAS_CONCURRENTES = 10;

    private final int jugadoresPorPartida;
    private final Semaphore semaforoConexiones;
    private final ExecutorService poolHilos;
    private final Map<String, PartidaOca> partidasActivas;
    private final AtomicInteger contadorSalas;
    private final Object lockAsignacionSala;

    private volatile boolean servidorActivo;
    private ServerSocket serverSocket;

    public ServidorOca(int jugadoresPorPartida) {
        this.jugadoresPorPartida = jugadoresPorPartida;
        int maxConexionesGlobales = MAX_PARTIDAS_CONCURRENTES * jugadoresPorPartida;
        this.semaforoConexiones = new Semaphore(maxConexionesGlobales, true);
        this.poolHilos = Executors.newCachedThreadPool();
        this.partidasActivas = new ConcurrentHashMap<String, PartidaOca>();
        this.contadorSalas = new AtomicInteger(1);
        this.lockAsignacionSala = new Object();
        this.servidorActivo = true;
    }

    public static void main(String[] args) {
        BufferedReader teclado = null;
        try {
            teclado = new BufferedReader(new InputStreamReader(System.in, "UTF-8"));

            System.out.println("==============================================================");
            System.out.println("     SERVIDOR DEL JUEGO DE LA OCA - SISTEMAS DISTRIBUIDOS     ");
            System.out.println("==============================================================");
            System.out.println("Puerto TCP del servicio        : " + PUERTO_SERVIDOR);
            System.out.println("Máx. partidas simultáneas      : " + MAX_PARTIDAS_CONCURRENTES);
            System.out.println("--------------------------------------------------------------");

            System.out.print("¿Deseas consultar el historial de partidas XML antes de empezar? (S/N): ");
            String verXML = teclado.readLine();
            if (verXML != null && verXML.trim().equalsIgnoreCase("S")) {
                GestorXMLPartida.mostrarResumenPartidasGuardadas();
            }

            int numJugadores = MAX_JUGADORES_POR_PARTIDA;
            while (true) {
                System.out.print("Introduce el número de jugadores por sala (2 a 4) [por defecto 4]: ");
                String lineaNum = teclado.readLine();
                if (lineaNum == null || lineaNum.trim().isEmpty()) {
                    numJugadores = MAX_JUGADORES_POR_PARTIDA;
                    break;
                }
                try {
                    int valor = Integer.parseInt(lineaNum.trim());
                    if (valor >= 2 && valor <= MAX_JUGADORES_POR_PARTIDA) {
                        numJugadores = valor;
                        break;
                    }
                } catch (NumberFormatException nfe) {
                    
                }
                System.out.println("Por favor, introduce un número válido entre 2 y 4.");
            }

            ServidorOca servidor = new ServidorOca(numJugadores);
            servidor.iniciar(teclado);

        } catch (IOException e) {
            e.printStackTrace();
        } finally {
            UtilidadesIO.cerrar(teclado);
        }
    }

    public void iniciar(BufferedReader teclado) {
        try {
            serverSocket = new ServerSocket(PUERTO_SERVIDOR);

            System.out.println("\n[SERVIDOR] Escuchando en puerto " + PUERTO_SERVIDOR
                    + " | Salas de " + jugadoresPorPartida + " jugadores (capacidad: "
                    + (MAX_PARTIDAS_CONCURRENTES * jugadoresPorPartida) + " clientes simultáneos).");
            System.out.println("[SERVIDOR] Comandos de consola disponibles: 'STATS' (ver XML) | 'SALIR' (apagar servidor).\n");

            Thread hiloConsola = new Thread(new GestorConsolaServidor(teclado), "Hilo-Consola-Servidor");
            hiloConsola.setDaemon(true);
            hiloConsola.start();

            while (servidorActivo) {
                try {
                    Socket socketCliente = serverSocket.accept();
                    if (semaforoConexiones.tryAcquire()) {
                        System.out.println("[SERVIDOR] Conexión aceptada desde "
                                + socketCliente.getInetAddress().getHostAddress() + ":" + socketCliente.getPort()
                                + " (Permisos disponibles en Semaphore: " + semaforoConexiones.availablePermits() + ")");
                        poolHilos.execute(new ManejadorCliente(socketCliente, this, semaforoConexiones));
                    } else {
                        rechazarConexionExtra(socketCliente);
                    }
                } catch (SocketException se) {
                    if (servidorActivo) {
                        se.printStackTrace();
                    }
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        } finally {
            detenerServidor();
        }
    }

    public PartidaOca asignarClienteAPartida(ManejadorCliente manejador, String nombreJugador) {
        if (!servidorActivo) {
            return null;
        }

        synchronized (lockAsignacionSala) {
            PartidaOca salaDisponible = null;

            for (PartidaOca candidata : partidasActivas.values()) {
                if (candidata.tieneHueco()) {
                    salaDisponible = candidata;
                    break;
                }
            }

            if (salaDisponible == null) {
                int numSala = contadorSalas.getAndIncrement();
                final PartidaOca nuevaSala = new PartidaOca(numSala, jugadoresPorPartida, this);
                partidasActivas.put(nuevaSala.getIdPartida(), nuevaSala);

                System.out.println("[SERVIDOR] Creada nueva sala concurrente: " + nuevaSala.getIdPartida()
                        + " (Salas activas: " + partidasActivas.size() + ")");

                poolHilos.execute(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            nuevaSala.getBarreraInicio().await();
                            nuevaSala.iniciarPartida();
                        } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                        }
                    }
                });

                salaDisponible = nuevaSala;
            }

            if (salaDisponible.registrarJugador(manejador, nombreJugador)) {
                return salaDisponible;
            }
            return null;
        }
    }

    public void eliminarPartidaFinalizada(PartidaOca partida) {
        if (partida != null) {
            partidasActivas.remove(partida.getIdPartida());
            System.out.println("[SERVIDOR] Sala " + partida.getIdPartida()
                    + " cerrada y liberada (Salas activas restantes: " + partidasActivas.size() + ")");
        }
    }

    private boolean servidorDetenido = false;

    public synchronized void detenerServidor() {
        if (servidorDetenido) {
            return;
        }
        servidorDetenido = true;
        servidorActivo = false;
        UtilidadesIO.cerrar(serverSocket);
        poolHilos.shutdownNow();

        System.out.println("\n[SERVIDOR] Resumen de partidas guardadas:");
        GestorXMLPartida.mostrarResumenPartidasGuardadas();
        System.out.println("[SERVIDOR] Recursos liberados y servidor finalizado.");
    }

    private static void rechazarConexionExtra(Socket socketExtra) {
        ObjectOutputStream oos = null;
        try {
            oos = new ObjectOutputStream(socketExtra.getOutputStream());
            oos.writeObject(new Mensaje(TipoMensaje.ERROR,
                    "Servidor completo: límite máximo de partidas y jugadores simultáneos alcanzado."));
            oos.flush();
        } catch (IOException e) {

        } finally {
            UtilidadesIO.cerrar(oos);
            UtilidadesIO.cerrar(socketExtra);
        }
    }

    private class GestorConsolaServidor implements Runnable {
        private final BufferedReader teclado;

        public GestorConsolaServidor(BufferedReader teclado) {
            this.teclado = teclado;
        }

        @Override
        public void run() {
            try {
                while (servidorActivo) {
                    String comando = teclado.readLine();
                    if (comando == null) {
                        break;
                    }
                    comando = comando.trim();
                    if (comando.equalsIgnoreCase("SALIR")) {
                        System.out.println("[SERVIDOR] Apagando servidor por orden de consola...");
                        servidorActivo = false;
                        UtilidadesIO.cerrar(serverSocket);
                        break;
                    } else if (comando.equalsIgnoreCase("STATS")) {
                        System.out.println("[SERVIDOR] Salas activas en este momento: " + partidasActivas.size());
                        GestorXMLPartida.mostrarResumenPartidasGuardadas();
                    }
                }
            } catch (IOException e) {
               
            }
        }
    }
}
package oca.servidor;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;

import oca.comun.EstadoJugador;
import oca.comun.Mensaje;
import oca.comun.TipoMensaje;
import oca.servidor.TableroOca.ResultadoMovimiento;

public class PartidaOca {

    private static final long PERIODO_MONITOR_MS = 30000L;

    private final int numeroSala;
    private final String idPartida;
    private final int numJugadoresEsperados;
    private final ServidorOca servidor;
    private final CountDownLatch barreraInicio;
    private final List<ManejadorCliente> clientesConectados;
    private final List<EstadoJugador> estadosJugadores;
    private final List<EventoMovimiento> historialMovimientos;
    private final Random generadorDado;

    private MonitorTiempoPartida monitorTimer;
    private String fechaInicio;
    private String fechaFin;
    private int indiceTurnoActual;
    private boolean enCurso;
    private boolean finalizada;

    public PartidaOca(int numeroSala, int numJugadoresEsperados, ServidorOca servidor) {
        SimpleDateFormat sdfId = new SimpleDateFormat("yyyyMMdd_HHmmss");
        this.numeroSala = numeroSala;
        this.idPartida = "PARTIDA_S" + numeroSala + "_" + sdfId.format(new Date());
        this.numJugadoresEsperados = numJugadoresEsperados;
        this.servidor = servidor;
        this.barreraInicio = new CountDownLatch(numJugadoresEsperados);
        this.clientesConectados = Collections.synchronizedList(new ArrayList<ManejadorCliente>());
        this.estadosJugadores = new ArrayList<EstadoJugador>();
        this.historialMovimientos = new ArrayList<EventoMovimiento>();
        this.generadorDado = new Random();
        this.indiceTurnoActual = 0;
        this.enCurso = false;
        this.finalizada = false;
    }

    public int getNumeroSala() {
        return numeroSala;
    }

    public String getIdPartida() {
        return idPartida;
    }

    public CountDownLatch getBarreraInicio() {
        return barreraInicio;
    }

    public synchronized boolean tieneHueco() {
        return !enCurso && !finalizada && estadosJugadores.size() < numJugadoresEsperados;
    }

    public synchronized boolean isEnCurso() {
        return enCurso;
    }

    public synchronized boolean isFinalizada() {
        return finalizada;
    }

    public synchronized String obtenerResumenMonitor() {
        if (!enCurso || estadosJugadores.isEmpty()) {
            return "Sala " + numeroSala + " (" + idPartida + ") sin iniciar";
        }
        EstadoJugador actual = estadosJugadores.get(indiceTurnoActual);
        return "Sala " + numeroSala + " (" + idPartida + ") | Jugadores conectados: " + contarJugadoresConectados()
                + "/" + numJugadoresEsperados + " | Turno de: " + actual.getNombre()
                + " (Casilla " + actual.getCasillaActual() + ") | Movimientos: " + historialMovimientos.size();
    }

    public synchronized boolean registrarJugador(ManejadorCliente manejador, String nombrePropuesto) {
        if (enCurso || finalizada || estadosJugadores.size() >= numJugadoresEsperados) {
            return false;
        }

        String nombreFinal = nombrePropuesto.trim();
        if (nombreFinal.isEmpty()) {
            nombreFinal = "Jugador";
        }
        for (EstadoJugador ej : estadosJugadores) {
            if (ej.getNombre().equalsIgnoreCase(nombreFinal)) {
                nombreFinal = nombreFinal + "_" + (estadosJugadores.size() + 1);
                break;
            }
        }

        int orden = estadosJugadores.size() + 1;
        EstadoJugador nuevoEstado = new EstadoJugador(nombreFinal, orden);
        estadosJugadores.add(nuevoEstado);
        clientesConectados.add(manejador);
        manejador.setEstadoJugador(nuevoEstado);

        manejador.enviarMensaje(new Mensaje(TipoMensaje.BIENVENIDA,
                "Bienvenido a la Sala " + numeroSala + " (" + idPartida + ") como '" + nombreFinal
                + "' (Turno " + orden + "). Esperando a que se completen los " + numJugadoresEsperados
                + " jugadores (" + estadosJugadores.size() + "/" + numJugadoresEsperados + ")..."));

        difundirMensaje(new Mensaje(TipoMensaje.ESTADO_PARTIDA,
                "[Sala " + numeroSala + " - Espera] Se ha unido " + nombreFinal + " (" + estadosJugadores.size()
                + "/" + numJugadoresEsperados + " jugadores listos).",
                "", obtenerCopiaEstados()));

        barreraInicio.countDown();
        return true;
    }

    public synchronized void iniciarPartida() {
        if (enCurso || finalizada) {
            return;
        }
        if (contarJugadoresConectados() < 2) {
            finalizarPartida("CANCELADA_POR_ABANDONO", "Sin ganador (jugadores insuficientes al iniciar)");
            return;
        }
        this.fechaInicio = formatearFechaActual();
        this.enCurso = true;
        this.indiceTurnoActual = 0;

        this.monitorTimer = new MonitorTiempoPartida(this);
        this.monitorTimer.iniciarMonitorizacion(PERIODO_MONITOR_MS);

        System.out.println("[SALA " + numeroSala + "] ¡Comienza la partida " + idPartida + "!");
        avanzarHastaJugadorDisponible(false);
        notificarTurnoActual("¡Comienza el Juego de la Oca en la Sala " + numeroSala
                + "! Todos los jugadores están en la casilla 1.");
    }

    public synchronized void procesarTirada(ManejadorCliente solicitante) {
        if (!enCurso || finalizada) {
            solicitante.enviarMensaje(new Mensaje(TipoMensaje.ERROR, "La partida no está en curso."));
            return;
        }

        EstadoJugador jugadorEnTurno = estadosJugadores.get(indiceTurnoActual);
        if (solicitante.getEstadoJugador() != jugadorEnTurno) {
            solicitante.enviarMensaje(new Mensaje(TipoMensaje.ERROR,
                    "No es tu turno. Actualmente es el turno de " + jugadorEnTurno.getNombre() + "."));
            return;
        }

        int dado = generadorDado.nextInt(6) + 1;
        int casillaOrigen = jugadorEnTurno.getCasillaActual();
        jugadorEnTurno.incrementarTiradas();

        ResultadoMovimiento res = TableroOca.aplicarMovimiento(jugadorEnTurno.getNombre(), casillaOrigen, dado);
        jugadorEnTurno.setCasillaActual(res.getCasillaFinal());
        if (!"NORMAL".equals(res.getTipoCasilla())) {
            jugadorEnTurno.incrementarCasillasEspeciales();
        }
        if (res.getPenalizacion() > 0) {
            jugadorEnTurno.setTurnosPenalizacion(res.getPenalizacion());
        }

        int numMov = historialMovimientos.size() + 1;
        historialMovimientos.add(new EventoMovimiento(numMov, jugadorEnTurno.getNombre(), dado,
                casillaOrigen, res.getCasillaFinal(), res.getTipoCasilla(),
                res.getPenalizacion(), res.isTurnoExtra(), res.getExplicacion()));

        System.out.println("[SALA " + numeroSala + " - JUGADA #" + numMov + "] " + res.getExplicacion());

        if (res.getCasillaFinal() == TableroOca.CASILLA_META) {
            difundirMensaje(new Mensaje(TipoMensaje.RESULTADO_TIRADA,
                    res.getExplicacion(), jugadorEnTurno.getNombre(), obtenerCopiaEstados()));
            finalizarPartida("COMPLETADA", jugadorEnTurno.getNombre());
            return;
        }

        if (!res.isTurnoExtra()) {
            avanzarHastaJugadorDisponible(true);
        }

        notificarTurnoActual(res.getExplicacion());
    }

    public synchronized void gestionarTimeoutTurno(ManejadorCliente manejador) {
        if (!enCurso || finalizada) {
            return;
        }
        EstadoJugador jugadorEnTurno = estadosJugadores.get(indiceTurnoActual);
        if (manejador.getEstadoJugador() == jugadorEnTurno) {
            String aviso = "[SALA " + numeroSala + " - TIEMPO AGOTADO] " + jugadorEnTurno.getNombre()
                    + " tardó demasiado en lanzar el dado. Se salta su turno automáticamente.";
            System.out.println(aviso);
            avanzarHastaJugadorDisponible(true);
            notificarTurnoActual(aviso);
        }
    }

    public synchronized void manejarDesconexion(ManejadorCliente manejador) {
        EstadoJugador ej = manejador.getEstadoJugador();
        clientesConectados.remove(manejador);
        if (ej == null || !ej.isConectado()) {
            return;
        }
        ej.setConectado(false);
        String msgDesconexion = "[SALA " + numeroSala + " - DESCONEXIÓN] El jugador "
                + ej.getNombre() + " ha abandonado la partida.";
        System.out.println(msgDesconexion);

        if (!enCurso && !finalizada) {
            if (contarJugadoresConectados() == 0) {
                while (barreraInicio.getCount() > 0) {
                    barreraInicio.countDown();
                }
                finalizarPartida("CANCELADA_POR_ABANDONO", "Ninguno (sala vaciada antes de iniciar)");
            } else {
                difundirMensaje(new Mensaje(TipoMensaje.ESTADO_PARTIDA, msgDesconexion, "", obtenerCopiaEstados()));
            }
            return;
        }

        if (finalizada) {
            return;
        }

        int conectadosRestantes = contarJugadoresConectados();
        if (conectadosRestantes == 0) {
            finalizarPartida("CANCELADA_POR_ABANDONO", "Ninguno (todos los jugadores se desconectaron)");
            return;
        } else if (conectadosRestantes == 1 && numJugadoresEsperados > 1) {
            EstadoJugador unicoSuperviviente = obtenerUnicoConectado();
            String nombreGanador = unicoSuperviviente != null
                    ? unicoSuperviviente.getNombre() + " (por abandono del resto)"
                    : "Sin ganador";
            difundirMensaje(new Mensaje(TipoMensaje.ESTADO_PARTIDA, msgDesconexion, "", obtenerCopiaEstados()));
            finalizarPartida("COMPLETADA", nombreGanador);
            return;
        }

        if (estadosJugadores.get(indiceTurnoActual) == ej) {
            avanzarHastaJugadorDisponible(true);
            notificarTurnoActual(msgDesconexion + " El turno pasa al siguiente jugador.");
        } else {
            String actual = estadosJugadores.get(indiceTurnoActual).getNombre();
            difundirMensaje(new Mensaje(TipoMensaje.ESTADO_PARTIDA,
                    msgDesconexion + " Sigue siendo el turno de " + actual + ".",
                    actual, obtenerCopiaEstados()));
        }
    }

    private void avanzarHastaJugadorDisponible(boolean avanzarPrimero) {
        int total = estadosJugadores.size();
        if (avanzarPrimero) {
            indiceTurnoActual = (indiceTurnoActual + 1) % total;
        }

        int vueltasSeguridad = 0;
        while (vueltasSeguridad < total * 4) {
            EstadoJugador candidato = estadosJugadores.get(indiceTurnoActual);
            if (!candidato.isConectado()) {
                indiceTurnoActual = (indiceTurnoActual + 1) % total;
            } else if (candidato.getTurnosPenalizacion() > 0) {
                int restantes = candidato.getTurnosPenalizacion() - 1;
                candidato.setTurnosPenalizacion(restantes);
                String avisoCastigo = "[SALA " + numeroSala + " - PENALIZACIÓN] " + candidato.getNombre()
                        + " cumple 1 turno sin tirar en la casilla " + candidato.getCasillaActual()
                        + " (le quedan " + restantes + " turno(s) de penalización).";
                System.out.println(avisoCastigo);
                difundirMensaje(new Mensaje(TipoMensaje.ESTADO_PARTIDA, avisoCastigo, "", obtenerCopiaEstados()));
                indiceTurnoActual = (indiceTurnoActual + 1) % total;
            } else {
                break;
            }
            vueltasSeguridad++;
        }
    }

    private void notificarTurnoActual(String detalleJugadaAnterior) {
        EstadoJugador jugadorActivo = estadosJugadores.get(indiceTurnoActual);
        String nombreTurno = jugadorActivo.getNombre();

        difundirMensaje(new Mensaje(TipoMensaje.ESTADO_PARTIDA,
                detalleJugadaAnterior + "\n>>> [Sala " + numeroSala + "] Turno actual: " + nombreTurno
                + " (Casilla " + jugadorActivo.getCasillaActual() + ")",
                nombreTurno, obtenerCopiaEstados()));

        synchronized (clientesConectados) {
            for (ManejadorCliente mc : clientesConectados) {
                if (mc.getEstadoJugador() == jugadorActivo) {
                    mc.enviarMensaje(new Mensaje(TipoMensaje.TU_TURNO,
                            "¡Es tu turno, " + nombreTurno + "! Pulsa ENTER para lanzar el dado (o escribe SALIR).",
                            nombreTurno, obtenerCopiaEstados()));
                    break;
                }
            }
        }
    }

    private void finalizarPartida(String estadoFinal, String ganador) {
        if (this.finalizada) {
            return;
        }
        this.enCurso = false;
        this.finalizada = true;
        this.fechaFin = formatearFechaActual();
        if (this.fechaInicio == null) {
            this.fechaInicio = this.fechaFin;
        }

        if (this.monitorTimer != null) {
            this.monitorTimer.detenerMonitorizacion();
        }

        String rutaXML = GestorXMLPartida.guardarPartidaXML(
                idPartida, fechaInicio, fechaFin, estadoFinal, ganador,
                estadosJugadores, historialMovimientos);

        String resumen = "\n======================================================\n"
                + "         ¡FIN DE LA PARTIDA (SALA " + numeroSala + ")!         \n"
                + "  ID Partida: " + idPartida + "\n"
                + "  Ganador: " + ganador + "\n"
                + "  Partida registrada en XML: " + rutaXML + "\n"
                + "======================================================";

        System.out.println(resumen);
        difundirMensaje(new Mensaje(TipoMensaje.FIN_PARTIDA, resumen, "", obtenerCopiaEstados()));

        if (servidor != null) {
            servidor.eliminarPartidaFinalizada(this);
        }
    }

    private void difundirMensaje(Mensaje mensaje) {
        synchronized (clientesConectados) {
            for (ManejadorCliente cliente : clientesConectados) {
                cliente.enviarMensaje(mensaje);
            }
        }
    }

    private List<EstadoJugador> obtenerCopiaEstados() {
        List<EstadoJugador> copia = new ArrayList<EstadoJugador>();
        for (EstadoJugador ej : estadosJugadores) {
            EstadoJugador clon = new EstadoJugador(ej.getNombre(), ej.getOrdenTurno());
            clon.setCasillaActual(ej.getCasillaActual());
            clon.setTurnosPenalizacion(ej.getTurnosPenalizacion());
            clon.setConectado(ej.isConectado());
            for (int i = 0; i < ej.getNumeroTiradas(); i++) {
                clon.incrementarTiradas();
            }
            for (int i = 0; i < ej.getCasillasEspecialesPisadas(); i++) {
                clon.incrementarCasillasEspeciales();
            }
            copia.add(clon);
        }
        return copia;
    }

    private int contarJugadoresConectados() {
        int cont = 0;
        for (EstadoJugador ej : estadosJugadores) {
            if (ej.isConectado()) {
                cont++;
            }
        }
        return cont;
    }

    private EstadoJugador obtenerUnicoConectado() {
        for (EstadoJugador ej : estadosJugadores) {
            if (ej.isConectado()) {
                return ej;
            }
        }
        return null;
    }

    private String formatearFechaActual() {
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss");
        return sdf.format(new Date());
    }
}
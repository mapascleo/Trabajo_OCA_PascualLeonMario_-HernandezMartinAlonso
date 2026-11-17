package es.unirioja.sdis.oca.servidor;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;

import es.unirioja.sdis.oca.comun.EstadoJugador;
import es.unirioja.sdis.oca.comun.Mensaje;
import es.unirioja.sdis.oca.comun.TipoMensaje;
import es.unirioja.sdis.oca.servidor.TableroOca.ResultadoMovimiento;

public class PartidaOca {

    private final String idPartida;
    private final int numJugadoresEsperados;
    private final CountDownLatch barreraInicio;
    private final List<ManejadorCliente> clientesConectados;
    private final List<EstadoJugador> estadosJugadores;
    private final List<EventoMovimiento> historialMovimientos;
    private final Random generadorDado;

    private int indiceTurnoActual;
    private boolean enCurso;
    private boolean finalizada;

    public PartidaOca(int numJugadoresEsperados) {
        SimpleDateFormat sdfId = new SimpleDateFormat("yyyyMMdd_HHmmss");
        this.idPartida = "PARTIDA_" + sdfId.format(new Date());
        this.numJugadoresEsperados = numJugadoresEsperados;
        this.barreraInicio = new CountDownLatch(numJugadoresEsperados);
        this.clientesConectados = new ArrayList<ManejadorCliente>();
        this.estadosJugadores = new ArrayList<EstadoJugador>();
        this.historialMovimientos = new ArrayList<EventoMovimiento>();
        this.generadorDado = new Random();
        this.indiceTurnoActual = 0;
        this.enCurso = false;
        this.finalizada = false;
    }

    public CountDownLatch getBarreraInicio() {
        return barreraInicio;
    }

    public boolean isFinalizada() {
        return finalizada;
    }

    
    public boolean registrarJugador(ManejadorCliente manejador, String nombrePropuesto) {
        if (enCurso || finalizada || estadosJugadores.size() >= numJugadoresEsperados) {
            return false;
        }
        String nombreFinal = nombrePropuesto.trim().isEmpty() ? "Jugador" : nombrePropuesto.trim();
        int orden = estadosJugadores.size() + 1;
        EstadoJugador nuevoEstado = new EstadoJugador(nombreFinal, orden);
        estadosJugadores.add(nuevoEstado);
        clientesConectados.add(manejador);
        manejador.setEstadoJugador(nuevoEstado);

        manejador.enviarMensaje(new Mensaje(TipoMensaje.BIENVENIDA,
                "Bienvenido " + nombreFinal + " (Turno " + orden + "). Esperando jugadores..."));
        difundirMensaje(new Mensaje(TipoMensaje.ESTADO_PARTIDA,
                "Se ha unido " + nombreFinal + " (" + estadosJugadores.size() + "/" + numJugadoresEsperados + ")",
                "", estadosJugadores));

        barreraInicio.countDown();
        return true;
    }

    public void iniciarPartida() {
        this.enCurso = true;
        this.indiceTurnoActual = 0;
        System.out.println("[SERVIDOR] Comienza la partida " + idPartida);
        notificarTurnoActual("¡Comienza la partida!");
    }

    
    public void procesarTirada(ManejadorCliente solicitante) {
        if (!enCurso || finalizada) {
            return;
        }
        EstadoJugador jugadorEnTurno = estadosJugadores.get(indiceTurnoActual);
        if (solicitante.getEstadoJugador() != jugadorEnTurno) {
            solicitante.enviarMensaje(new Mensaje(TipoMensaje.ERROR, "No es tu turno."));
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

        if (res.getCasillaFinal() == TableroOca.CASILLA_META) {
            this.enCurso = false;
            this.finalizada = true;
            difundirMensaje(new Mensaje(TipoMensaje.FIN_PARTIDA,
                    "¡FIN DE LA PARTIDA! Ganador: " + jugadorEnTurno.getNombre(), "", estadosJugadores));
            return;
        }

        if (!res.isTurnoExtra()) {
            avanzarTurno();
        }
        notificarTurnoActual(res.getExplicacion());
    }

    private void avanzarTurno() {
        int total = estadosJugadores.size();
        indiceTurnoActual = (indiceTurnoActual + 1) % total;
        for (int i = 0; i < total * 4; i++) {
            EstadoJugador candidato = estadosJugadores.get(indiceTurnoActual);
            if (candidato.getTurnosPenalizacion() > 0) {
                candidato.setTurnosPenalizacion(candidato.getTurnosPenalizacion() - 1);
                indiceTurnoActual = (indiceTurnoActual + 1) % total;
            } else {
                break;
            }
        }
    }

    private void notificarTurnoActual(String detalle) {
        EstadoJugador activo = estadosJugadores.get(indiceTurnoActual);
        difundirMensaje(new Mensaje(TipoMensaje.ESTADO_PARTIDA,
                detalle + "\n>>> Turno de: " + activo.getNombre(),
                activo.getNombre(), estadosJugadores));

        for (ManejadorCliente mc : clientesConectados) {
            if (mc.getEstadoJugador() == activo) {
                mc.enviarMensaje(new Mensaje(TipoMensaje.TU_TURNO,
                        "¡Es tu turno, " + activo.getNombre() + "! Pulsa ENTER para tirar.",
                        activo.getNombre(), estadosJugadores));
                break;
            }
        }
    }

    private void difundirMensaje(Mensaje mensaje) {
        for (ManejadorCliente cliente : clientesConectados) {
            cliente.enviarMensaje(mensaje);
        }
    }
}
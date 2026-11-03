package oca.comun;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class Mensaje implements Serializable {
    private static final long serialVersionUID = 102L;

    private TipoMensaje tipo;
    private String contenido;
    private String jugadorActual;
    private List<EstadoJugador> estadoJugadores;

    public Mensaje(TipoMensaje tipo, String contenido) {
        this.tipo = tipo;
        this.contenido = contenido;
        this.jugadorActual = "";
        this.estadoJugadores = new ArrayList<EstadoJugador>();
    }

    public Mensaje(TipoMensaje tipo, String contenido, String jugadorActual, List<EstadoJugador> estadoJugadores) {
        this.tipo = tipo;
        this.contenido = contenido;
        this.jugadorActual = jugadorActual;
        this.estadoJugadores = estadoJugadores != null
                ? new ArrayList<EstadoJugador>(estadoJugadores)
                : new ArrayList<EstadoJugador>();
    }

    public TipoMensaje getTipo() {
        return tipo;
    }

    public String getContenido() {
        return contenido;
    }

    public String getJugadorActual() {
        return jugadorActual;
    }

    public List<EstadoJugador> getEstadoJugadores() {
        return estadoJugadores;
    }
}
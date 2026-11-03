package oca.comun;

import java.io.Serializable;

public class EstadoJugador implements Serializable {
    private static final long serialVersionUID = 101L;

    private String nombre;
    private int ordenTurno;
    private int casillaActual;
    private int turnosPenalizacion;
    private boolean conectado;
    private int numeroTiradas;
    private int casillasEspecialesPisadas;

    public EstadoJugador(String nombre, int ordenTurno) {
        this.nombre = nombre;
        this.ordenTurno = ordenTurno;
        this.casillaActual = 1; 
        this.turnosPenalizacion = 0;
        this.conectado = true;
        this.numeroTiradas = 0;
        this.casillasEspecialesPisadas = 0;
    }

    public String getNombre() {
        return nombre;
    }

    public int getOrdenTurno() {
        return ordenTurno;
    }

    public int getCasillaActual() {
        return casillaActual;
    }

    public void setCasillaActual(int casillaActual) {
        this.casillaActual = casillaActual;
    }

    public int getTurnosPenalizacion() {
        return turnosPenalizacion;
    }

    public void setTurnosPenalizacion(int turnosPenalizacion) {
        this.turnosPenalizacion = turnosPenalizacion;
    }

    public boolean isConectado() {
        return conectado;
    }

    public void setConectado(boolean conectado) {
        this.conectado = conectado;
    }

    public int getNumeroTiradas() {
        return numeroTiradas;
    }

    public void incrementarTiradas() {
        this.numeroTiradas++;
    }

    public int getCasillasEspecialesPisadas() {
        return casillasEspecialesPisadas;
    }

    public void incrementarCasillasEspeciales() {
        this.casillasEspecialesPisadas++;
    }

    @Override
    public String toString() {
        String estadoConexion = conectado ? "Conectado" : "Desconectado";
        String castigo = turnosPenalizacion > 0 ? " [Penalizado: " + turnosPenalizacion + " turno(s)]" : "";
        return String.format("J%d - %-12s | Casilla: %2d/63 | Tiradas: %2d | Especiales: %2d | (%s)%s",
                ordenTurno, nombre, casillaActual, numeroTiradas, casillasEspecialesPisadas, estadoConexion, castigo);
    }
}
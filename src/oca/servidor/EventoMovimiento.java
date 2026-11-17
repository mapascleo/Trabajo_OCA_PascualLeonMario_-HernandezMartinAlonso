package oca.servidor;

public class EventoMovimiento {
    private int numeroMovimiento;
    private String jugador;
    private int valorDado;
    private int casillaOrigen;
    private int casillaDestino;
    private String tipoCasillaEspecial;
    private int turnosPenalizacionAplicados;
    private boolean repiteTurno;
    private String descripcionAccion;

    public EventoMovimiento(int numeroMovimiento, String jugador, int valorDado, int casillaOrigen,
                            int casillaDestino, String tipoCasillaEspecial, int turnosPenalizacionAplicados,
                            boolean repiteTurno, String descripcionAccion) {
        this.numeroMovimiento = numeroMovimiento;
        this.jugador = jugador;
        this.valorDado = valorDado;
        this.casillaOrigen = casillaOrigen;
        this.casillaDestino = casillaDestino;
        this.tipoCasillaEspecial = tipoCasillaEspecial;
        this.turnosPenalizacionAplicados = turnosPenalizacionAplicados;
        this.repiteTurno = repiteTurno;
        this.descripcionAccion = descripcionAccion;
    }

    public int getNumeroMovimiento() {
        return numeroMovimiento;
    }

    public String getJugador() {
        return jugador;
    }

    public int getValorDado() {
        return valorDado;
    }

    public int getCasillaOrigen() {
        return casillaOrigen;
    }

    public int getCasillaDestino() {
        return casillaDestino;
    }

    public String getTipoCasillaEspecial() {
        return tipoCasillaEspecial;
    }

    public int getTurnosPenalizacionAplicados() {
        return turnosPenalizacionAplicados;
    }

    public boolean isRepiteTurno() {
        return repiteTurno;
    }

    public String getDescripcionAccion() {
        return descripcionAccion;
    }
}package es.unirioja.sdis.oca.servidor;

public class EventoMovimiento {
    private int numeroMovimiento;
    private String jugador;
    private int valorDado;
    private int casillaOrigen;
    private int casillaDestino;
    private String tipoCasillaEspecial;
    private int turnosPenalizacionAplicados;
    private boolean repiteTurno;
    private String descripcionAccion;

    public EventoMovimiento(int numeroMovimiento, String jugador, int valorDado, int casillaOrigen,
                            int casillaDestino, String tipoCasillaEspecial, int turnosPenalizacionAplicados,
                            boolean repiteTurno, String descripcionAccion) {
        this.numeroMovimiento = numeroMovimiento;
        this.jugador = jugador;
        this.valorDado = valorDado;
        this.casillaOrigen = casillaOrigen;
        this.casillaDestino = casillaDestino;
        this.tipoCasillaEspecial = tipoCasillaEspecial;
        this.turnosPenalizacionAplicados = turnosPenalizacionAplicados;
        this.repiteTurno = repiteTurno;
        this.descripcionAccion = descripcionAccion;
    }

    public int getNumeroMovimiento() { return numeroMovimiento; }
    public String getJugador() { return jugador; }
    public int getValorDado() { return valorDado; }
    public int getCasillaOrigen() { return casillaOrigen; }
    public int getCasillaDestino() { return casillaDestino; }
    public String getTipoCasillaEspecial() { return tipoCasillaEspecial; }
    public int getTurnosPenalizacionAplicados() { return turnosPenalizacionAplicados; }
    public boolean isRepiteTurno() { return repiteTurno; }
    public String getDescripcionAccion() { return descripcionAccion; }
}
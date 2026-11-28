package oca.servidor;

import java.util.Date;
import java.util.Timer;
import java.util.TimerTask;

public class MonitorTiempoPartida extends TimerTask {

    private final PartidaOca partida;
    private final Timer timer;
    private final long instanteInicioMs;

    public MonitorTiempoPartida(PartidaOca partida) {
        this.partida = partida;
        this.timer = new Timer("Timer-Monitor-Partida", true);
        this.instanteInicioMs = System.currentTimeMillis();
    }

    public void iniciarMonitorizacion(long periodoMs) {
        this.timer.scheduleAtFixedRate(this, periodoMs, periodoMs);
    }

    public void detenerMonitorizacion() {
        this.timer.cancel();
    }

    @Override
    public void run() {
        if (partida.isFinalizada()) {
            detenerMonitorizacion();
            return;
        }
        long segundosTranscurridos = (System.currentTimeMillis() - instanteInicioMs) / 1000;
        System.out.println("[TIMER MONITOR - " + new Date() + "] Tiempo en curso: "
                + segundosTranscurridos + "s | " + partida.obtenerResumenMonitor());
    }
}
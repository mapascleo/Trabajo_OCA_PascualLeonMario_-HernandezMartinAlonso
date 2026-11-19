package es.unirioja.sdis.oca.servidor;

public class TableroOca {

    public static final int CASILLA_META = 63;
    private static final int[] CASILLAS_OCA = {5, 9, 14, 18, 23, 27, 32, 36, 41, 45, 50, 54, 59};

    public static class ResultadoMovimiento {
        private final int casillaFinal;
        private final String tipoCasilla;
        private final int penalizacion;
        private final boolean turnoExtra;
        private final String explicacion;

        public ResultadoMovimiento(int casillaFinal, String tipoCasilla, int penalizacion,
                                   boolean turnoExtra, String explicacion) {
            this.casillaFinal = casillaFinal;
            this.tipoCasilla = tipoCasilla;
            this.penalizacion = penalizacion;
            this.turnoExtra = turnoExtra;
            this.explicacion = explicacion;
        }

        public int getCasillaFinal() { return casillaFinal; }
        public String getTipoCasilla() { return tipoCasilla; }
        public int getPenalizacion() { return penalizacion; }
        public boolean isTurnoExtra() { return turnoExtra; }
        public String getExplicacion() { return explicacion; }
    }

    public static ResultadoMovimiento aplicarMovimiento(String nombreJugador, int casillaOrigen, int dado) {
        int casillaProvisional = casillaOrigen + dado;
        StringBuilder texto = new StringBuilder();
        texto.append(nombreJugador).append(" lanza el dado y obtiene un ").append(dado)
             .append(" (avanza de ").append(casillaOrigen).append(" a ");

      
        if (casillaProvisional > CASILLA_META) {
            int exceso = casillaProvisional - CASILLA_META;
            casillaProvisional = CASILLA_META - exceso;
            texto.append(casillaProvisional).append(" tras rebotar en la casilla 63). ");
        } else {
            texto.append(casillaProvisional).append("). ");
        }

        if (casillaProvisional == CASILLA_META) {
            texto.append("¡Ha llegado exactamente al Jardín de la Oca (casilla 63) y gana la partida!");
            return new ResultadoMovimiento(CASILLA_META, "JARDIN_DE_LA_OCA", 0, false, texto.toString());
        }

        for (int i = 0; i < CASILLAS_OCA.length; i++) {
            if (casillaProvisional == CASILLAS_OCA[i]) {
              
                if (casillaProvisional == 59) {
                    texto.append("¡Casilla 59 (Oca)! Avanza directamente a la casilla 63 y gana la partida.");
                    return new ResultadoMovimiento(CASILLA_META, "OCA", 0, false, texto.toString());
                } else {
                    int siguienteOca = CASILLAS_OCA[i + 1];
                    texto.append("¡De oca a oca y tiro porque me toca! Salta a la oca en la casilla ")
                         .append(siguienteOca).append(" y vuelve a tirar.");
                    return new ResultadoMovimiento(siguienteOca, "OCA", 0, true, texto.toString());
                }
            }
        }

        switch (casillaProvisional) {
            case 6:
                texto.append("¡Casilla 6 (Puente)! De puente a puente y tiro porque me lleva la corriente: avanza a la 12 y repite turno.");
                return new ResultadoMovimiento(12, "PUENTE", 0, true, texto.toString());
            case 12:
                texto.append("¡Casilla 12 (Puente)! De puente a puente y tiro porque me lleva la corriente: retrocede a la 6 y repite turno.");
                return new ResultadoMovimiento(6, "PUENTE", 0, true, texto.toString());
            case 19:
                texto.append("¡Casilla 19 (La Posada)! Pierde 1 turno descansando.");
                return new ResultadoMovimiento(19, "POSADA", 1, false, texto.toString());
            case 31:
                texto.append("¡Casilla 31 (El Pozo)! Cae al pozo y pierde 2 turnos.");
                return new ResultadoMovimiento(31, "POZO", 2, false, texto.toString());
            case 42:
                texto.append("¡Casilla 42 (El Laberinto)! Se pierde en el laberinto y retrocede a la casilla 30.");
                return new ResultadoMovimiento(30, "LABERINTO", 0, false, texto.toString());
            case 52:
                texto.append("¡Casilla 52 (La Cárcel)! Queda encarcelado durante 3 turnos.");
                return new ResultadoMovimiento(52, "CARCEL", 3, false, texto.toString());
            case 58:
                texto.append("¡Casilla 58 (La Calavera)! Retrocede hasta la casilla de salida (casilla 1).");
                return new ResultadoMovimiento(1, "CALAVERA", 0, false, texto.toString());
            default:
                texto.append("Casilla normal.");
                return new ResultadoMovimiento(casillaProvisional, "NORMAL", 0, false, texto.toString());
        }
    }
}
package oca.servidor;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

public class AnalizadorEstadisticasXML {

    public static class ResumenPartida {
        private final String idPartida;
        private final boolean completada;
        private final String ganador;
        private final int totalMovimientos;
        private final int totalCasillasEspeciales;

        public ResumenPartida(String idPartida, boolean completada, String ganador,
                              int totalMovimientos, int totalCasillasEspeciales) {
            this.idPartida = idPartida;
            this.completada = completada;
            this.ganador = ganador;
            this.totalMovimientos = totalMovimientos;
            this.totalCasillasEspeciales = totalCasillasEspeciales;
        }

        public String getIdPartida() { return idPartida; }
        public boolean isCompletada() { return completada; }
        public String getGanador() { return ganador; }
        public int getTotalMovimientos() { return totalMovimientos; }
        public int getTotalCasillasEspeciales() { return totalCasillasEspeciales; }
    }

    public static class TareaAnalizarFichero implements Callable<ResumenPartida> {
        private final File fichero;

        public TareaAnalizarFichero(File fichero) {
            this.fichero = fichero;
        }

        @Override
        public ResumenPartida call() throws Exception {
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            DocumentBuilder db = dbf.newDocumentBuilder();
            Document doc = db.parse(fichero);

            Element root = doc.getDocumentElement();
            String id = root.getAttribute("id");
            boolean completada = "COMPLETADA".equals(root.getAttribute("estadoFinal"));

            String ganador = "";
            NodeList nodosGanador = root.getElementsByTagName("ganador");
            if (nodosGanador.getLength() > 0) {
                ganador = nodosGanador.item(0).getTextContent();
            }

            int totalMovs = 0;
            NodeList nodosTotalMovs = root.getElementsByTagName("totalMovimientos");
            if (nodosTotalMovs.getLength() > 0) {
                totalMovs = Integer.parseInt(nodosTotalMovs.item(0).getTextContent().trim());
            }

            int sumaEspeciales = 0;
            NodeList nodosEspeciales = root.getElementsByTagName("casillasEspeciales");
            for (int i = 0; i < nodosEspeciales.getLength(); i++) {
                sumaEspeciales += Integer.parseInt(nodosEspeciales.item(i).getTextContent().trim());
            }

            return new ResumenPartida(id, completada, ganador, totalMovs, sumaEspeciales);
        }
    }

    public static void analizarHistorialConcurrentemente(List<File> ficherosXML) {
        if (ficherosXML == null || ficherosXML.isEmpty()) {
            return;
        }

        int numHilos = Math.min(ficherosXML.size(), Runtime.getRuntime().availableProcessors());
        if (numHilos < 1) {
            numHilos = 1;
        }

        ExecutorService pool = Executors.newFixedThreadPool(numHilos);
        List<Callable<ResumenPartida>> tareas = new ArrayList<Callable<ResumenPartida>>();
        for (File f : ficherosXML) {
            tareas.add(new TareaAnalizarFichero(f));
        }

        try {
            List<Future<ResumenPartida>> futuros = pool.invokeAll(tareas);

            int partidasCompletadas = 0;
            int partidasCanceladas = 0;
            int sumaMovimientos = 0;
            int sumaEspecialesGlobal = 0;
            int minMovimientos = Integer.MAX_VALUE;
            String idPartidaMasCorta = "-";
            Map<String, Integer> victoriasPorJugador = new HashMap<String, Integer>();

            for (Future<ResumenPartida> fut : futuros) {
                try {
                    ResumenPartida res = fut.get();
                    if (res.isCompletada()) {
                        partidasCompletadas++;
                        if (res.getTotalMovimientos() > 0 && res.getTotalMovimientos() < minMovimientos) {
                            minMovimientos = res.getTotalMovimientos();
                            idPartidaMasCorta = res.getIdPartida() + " (" + minMovimientos + " movs)";
                        }
                        String gan = res.getGanador();
                        if (gan != null && !gan.isEmpty()) {
                            Integer prev = victoriasPorJugador.get(gan);
                            victoriasPorJugador.put(gan, prev == null ? 1 : prev + 1);
                        }
                    } else {
                        partidasCanceladas++;
                    }
                    sumaMovimientos += res.getTotalMovimientos();
                    sumaEspecialesGlobal += res.getTotalCasillasEspeciales();
                } catch (ExecutionException ee) {
                    System.out.println("[ESTADÍSTICAS] Error en tarea Callable: " + ee.getCause().getMessage());
                }
            }

            double mediaMovs = (double) sumaMovimientos / ficherosXML.size();
            System.out.println("=== MÉTRICAS GLOBALES (Calculadas con Callable/Future en " + numHilos + " hilo(s)) ===");
            System.out.println("  Total partidas analizadas  : " + ficherosXML.size()
                    + " (Completadas: " + partidasCompletadas + " | Canceladas: " + partidasCanceladas + ")");
            System.out.printf("  Media de tiradas/partida   : %.2f%n", mediaMovs);
            System.out.println("  Casillas especiales pisadas: " + sumaEspecialesGlobal);
            System.out.println("  Partida completada más rápida: " + idPartidaMasCorta);
            if (!victoriasPorJugador.isEmpty()) {
                System.out.println("  Victorias registradas      : " + victoriasPorJugador);
            }
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        } finally {
            pool.shutdown();
        }
    }
}

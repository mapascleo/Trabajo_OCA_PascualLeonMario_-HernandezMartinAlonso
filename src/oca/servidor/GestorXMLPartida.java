package oca.servidor;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import oca.comun.EstadoJugador;

public class GestorXMLPartida {

	private static final String DIRECTORIO_XML = "partidas_xml";

    public static String guardarPartidaXML(String idPartida, String fechaInicio, String fechaFin,
                                           String estadoFinal, String ganador,
                                           List<EstadoJugador> jugadores,
                                           List<EventoMovimiento> movimientos) {
        try {
            File carpeta = new File(DIRECTORIO_XML);
            if (!carpeta.exists()) {
                carpeta.mkdirs();
            }

            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            DocumentBuilder db = dbf.newDocumentBuilder();
            Document doc = db.newDocument();

            Element raizPartida = doc.createElement("partida");
            raizPartida.setAttribute("id", idPartida);
            raizPartida.setAttribute("estadoFinal", estadoFinal);
            doc.appendChild(raizPartida);

            Element elemFechas = doc.createElement("fechas");
            Element elemInicio = doc.createElement("inicio");
            elemInicio.setTextContent(fechaInicio);
            Element elemFin = doc.createElement("fin");
            elemFin.setTextContent(fechaFin);
            elemFechas.appendChild(elemInicio);
            elemFechas.appendChild(elemFin);
            raizPartida.appendChild(elemFechas);

            Element elemJugadores = doc.createElement("jugadores");
            for (EstadoJugador j : jugadores) {
                Element elemJugador = doc.createElement("jugador");
                elemJugador.setAttribute("idJugador", "J" + j.getOrdenTurno());
                elemJugador.setAttribute("ordenTurno", String.valueOf(j.getOrdenTurno()));
                elemJugador.setAttribute("estadoConexion", j.isConectado() ? "CONECTADO" : "DESCONECTADO");

                Element elemNombre = doc.createElement("nombre");
                elemNombre.setTextContent(j.getNombre());
                elemJugador.appendChild(elemNombre);

                Element elemEstadisticas = doc.createElement("estadisticas");
                Element elemTiradas = doc.createElement("tiradasRealizadas");
                elemTiradas.setTextContent(String.valueOf(j.getNumeroTiradas()));
                Element elemEspeciales = doc.createElement("casillasEspeciales");
                elemEspeciales.setTextContent(String.valueOf(j.getCasillasEspecialesPisadas()));
                Element elemCasillaFinal = doc.createElement("casillaFinal");
                elemCasillaFinal.setTextContent(String.valueOf(j.getCasillaActual()));

                elemEstadisticas.appendChild(elemTiradas);
                elemEstadisticas.appendChild(elemEspeciales);
                elemEstadisticas.appendChild(elemCasillaFinal);
                elemJugador.appendChild(elemEstadisticas);

                elemJugadores.appendChild(elemJugador);
            }
            raizPartida.appendChild(elemJugadores);

            Element elemMovimientos = doc.createElement("movimientos");
            for (EventoMovimiento mov : movimientos) {
                Element elemMov = doc.createElement("movimiento");
                elemMov.setAttribute("numero", String.valueOf(mov.getNumeroMovimiento()));
                elemMov.setAttribute("repiteTurno", mov.isRepiteTurno() ? "SI" : "NO");

                Element elemJugMov = doc.createElement("jugadorMovimiento");
                elemJugMov.setTextContent(mov.getJugador());
                Element elemDado = doc.createElement("dado");
                elemDado.setTextContent(String.valueOf(mov.getValorDado()));
                Element elemOrigen = doc.createElement("casillaOrigen");
                elemOrigen.setTextContent(String.valueOf(mov.getCasillaOrigen()));
                Element elemDestino = doc.createElement("casillaDestino");
                elemDestino.setTextContent(String.valueOf(mov.getCasillaDestino()));
                Element elemEspecial = doc.createElement("casillaEspecial");
                elemEspecial.setTextContent(mov.getTipoCasillaEspecial());
                Element elemPenalizacion = doc.createElement("penalizacion");
                elemPenalizacion.setTextContent(String.valueOf(mov.getTurnosPenalizacionAplicados()));
                Element elemAccion = doc.createElement("accion");
                elemAccion.setTextContent(mov.getDescripcionAccion());

                elemMov.appendChild(elemJugMov);
                elemMov.appendChild(elemDado);
                elemMov.appendChild(elemOrigen);
                elemMov.appendChild(elemDestino);
                elemMov.appendChild(elemEspecial);
                elemMov.appendChild(elemPenalizacion);
                elemMov.appendChild(elemAccion);

                elemMovimientos.appendChild(elemMov);
            }
            raizPartida.appendChild(elemMovimientos);

            Element elemResultado = doc.createElement("resultadoFinal");
            Element elemGanador = doc.createElement("ganador");
            elemGanador.setTextContent(ganador);
            Element elemTotalMov = doc.createElement("totalMovimientos");
            elemTotalMov.setTextContent(String.valueOf(movimientos.size()));
            elemResultado.appendChild(elemGanador);
            elemResultado.appendChild(elemTotalMov);
            raizPartida.appendChild(elemResultado);

            File archivoSalida = new File(carpeta, idPartida + ".xml");
            TransformerFactory transformerFactory = TransformerFactory.newInstance();
            Transformer transformer = transformerFactory.newTransformer();
          
            transformer.setOutputProperty(OutputKeys.INDENT, "yes");
            transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
            File dtdFile = new File("partida.dtd");
            if (dtdFile.exists()) {
                transformer.setOutputProperty(OutputKeys.DOCTYPE_SYSTEM, "../partida.dtd");
            }

            DOMSource source = new DOMSource(doc);
            StreamResult result = new StreamResult(archivoSalida);
            transformer.transform(source, result);

            return archivoSalida.getAbsolutePath();
        } catch (Exception e) {
            e.printStackTrace();
            return "Error al guardar XML: " + e.getMessage();
        }
    }

    public static void mostrarResumenPartidasGuardadas() {
        File carpeta = new File(DIRECTORIO_XML);
        if (!carpeta.exists()) {
            System.out.println("[XML] Todavía no existe el directorio '" + DIRECTORIO_XML + "'.");
            return;
        }
        String[] nombresArchivos = carpeta.list();
        if (nombresArchivos == null || nombresArchivos.length == 0) {
            System.out.println("[XML] No hay partidas registradas todavía.");
            return;
        }

        List<File> archivosXML = new ArrayList<File>();
        System.out.println("\n================ HISTORIAL DE PARTIDAS EN XML (DOM) ================");
        for (int i = 0; i < nombresArchivos.length; i++) {
            if (nombresArchivos[i].endsWith(".xml")) {
                File ficheroXML = new File(carpeta, nombresArchivos[i]);
                archivosXML.add(ficheroXML);
                analizarFicheroPartidaDOM(ficheroXML);
            }
        }
        AnalizadorEstadisticasXML.analizarHistorialConcurrentemente(archivosXML);
        System.out.println("====================================================================\n");
    }

    public static void analizarFicheroPartidaDOM(File ficheroXML) {
        try {
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            DocumentBuilder builder = dbf.newDocumentBuilder();
            Document doc = builder.parse(ficheroXML);

            Element root = doc.getDocumentElement();
            String id = root.getAttribute("id");
            String estado = root.getAttribute("estadoFinal");

            String inicio = obtenerTextoPrimerElemento(root, "inicio");
            String fin = obtenerTextoPrimerElemento(root, "fin");
            String ganador = obtenerTextoPrimerElemento(root, "ganador");
            String totalMovs = obtenerTextoPrimerElemento(root, "totalMovimientos");

            System.out.println("-> Partida ID: " + id + " | Estado: " + estado);
            System.out.println("   Inicio: " + inicio + " | Fin: " + fin);
            System.out.println("   Ganador: " + ganador + " | Total movimientos: " + totalMovs);

            NodeList listaJugadores = root.getElementsByTagName("jugador");
            System.out.println("   Participantes (" + listaJugadores.getLength() + "):");
            for (int j = 0; j < listaJugadores.getLength(); j++) {
                Element elemJug = (Element) listaJugadores.item(j);
                String orden = elemJug.getAttribute("ordenTurno");
                String conexion = elemJug.getAttribute("estadoConexion");
                String nombre = obtenerTextoPrimerElemento(elemJug, "nombre");
                String tiradas = obtenerTextoPrimerElemento(elemJug, "tiradasRealizadas");
                String especiales = obtenerTextoPrimerElemento(elemJug, "casillasEspeciales");
                String casillaFin = obtenerTextoPrimerElemento(elemJug, "casillaFinal");
                System.out.println("     * Turno " + orden + ": " + nombre + " | Casilla final: " + casillaFin
                        + " | Tiradas: " + tiradas + " | Especiales: " + especiales + " [" + conexion + "]");
            }

            NodeList listaMovimientos = root.getElementsByTagName("movimiento");
            System.out.println("   Detalle de jugadas registradas (" + listaMovimientos.getLength() + "):");
            for (int m = 0; m < listaMovimientos.getLength(); m++) {
                Element elemMov = (Element) listaMovimientos.item(m);
                String num = elemMov.getAttribute("numero");
                String accion = obtenerTextoPrimerElemento(elemMov, "accion");
                System.out.println("     [Mov " + num + "] " + accion);
            }
            System.out.println("--------------------------------------------------------------------");
        } catch (Exception e) {
            System.out.println("[XML] Error al parsear el archivo " + ficheroXML.getName() + ": " + e.getMessage());
        }
    }

    private static String obtenerTextoPrimerElemento(Element padre, String nombreEtiqueta) {
        NodeList lista = padre.getElementsByTagName(nombreEtiqueta);
        if (lista != null && lista.getLength() > 0) {
            return lista.item(0).getTextContent();
        }
        return "";
    }
    }
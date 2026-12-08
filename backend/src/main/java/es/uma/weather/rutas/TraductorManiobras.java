package es.uma.weather.rutas;

import es.uma.weather.rutas.AlternativaOsrm.ManiobraOsrm;
import java.util.List;
import java.util.Map;

/**
 * Convierte las maniobras de OSRM en pasos con la indicación en español (RF-8), en el mismo orden.
 *
 * <p>Tipos de OSRM: https://project-osrm.org/docs/v5.24.0/api/#stepmaneuver-object.
 */
final class TraductorManiobras {

    static final String VIA_SIN_NOMBRE = "la vía sin nombre";
    static final String LLEGADA = "Has llegado a tu destino";

    /** Modificadores de OSRM (dirección del giro). */
    private static final Map<String, String> GIROS =
            Map.of(
                    "uturn", "Da la vuelta",
                    "sharp right", "Gira bruscamente a la derecha",
                    "right", "Gira a la derecha",
                    "slight right", "Gira ligeramente a la derecha",
                    "straight", "Sigue recto",
                    "slight left", "Gira ligeramente a la izquierda",
                    "left", "Gira a la izquierda",
                    "sharp left", "Gira bruscamente a la izquierda");

    /** Giros dentro de una rotonda ({@code roundabout turn}). */
    private static final Map<String, String> GIROS_EN_ROTONDA =
            Map.of(
                    "uturn", "En la rotonda, da la vuelta",
                    "sharp right", "En la rotonda, gira bruscamente a la derecha",
                    "right", "En la rotonda, gira a la derecha",
                    "slight right", "En la rotonda, gira ligeramente a la derecha",
                    "straight", "En la rotonda, sigue recto",
                    "slight left", "En la rotonda, gira ligeramente a la izquierda",
                    "left", "En la rotonda, gira a la izquierda",
                    "sharp left", "En la rotonda, gira bruscamente a la izquierda");

    /** Tipos en los que el modificador dice hacia dónde girar. */
    private static final List<String> TIPOS_CON_GIRO =
            List.of("turn", "continue", "end of road", "fork", "merge", "on ramp", "off ramp");

    private TraductorManiobras() {}

    static List<Paso> pasos(List<ManiobraOsrm> maniobras) {
        return maniobras.stream().map(TraductorManiobras::paso).toList();
    }

    static Paso paso(ManiobraOsrm maniobra) {
        String calle = maniobra.calle() == null ? "" : maniobra.calle().strip();
        return new Paso(instruccion(maniobra, calle), calle, Math.round(maniobra.distanciaM()));
    }

    private static String instruccion(ManiobraOsrm maniobra, String calle) {
        boolean sinNombre = calle.isEmpty();
        String via = sinNombre ? VIA_SIN_NOMBRE : calle;
        String tipo = maniobra.tipo() == null ? "" : maniobra.tipo();
        // Map.of no admite buscar null: un paso sin modificador usa la cadena vacía.
        String modificador = maniobra.modificador() == null ? "" : maniobra.modificador();
        return switch (tipo) {
            case "arrive" -> LLEGADA;
            case "depart" -> "Empieza a caminar por " + via;
            case "roundabout", "rotary" ->
                    maniobra.salida() != null
                            ? "En la rotonda, toma la " + maniobra.salida() + ".ª salida por " + via
                            : "Entra en la rotonda y sal por " + via;
            case "exit roundabout", "exit rotary" -> "Sal de la rotonda por " + via;
            case "roundabout turn" ->
                    GIROS_EN_ROTONDA.containsKey(modificador)
                            ? GIROS_EN_ROTONDA.get(modificador) + " por " + via
                            : "Continúa por " + via;
            default -> {
                if (TIPOS_CON_GIRO.contains(tipo)
                        && GIROS.containsKey(modificador)
                        && !("straight".equals(modificador) && sinNombre)) {
                    yield GIROS.get(modificador) + " por " + via;
                }
                // new name, notification, use lane, tipos nuevos de OSRM o seguir recto por una
                // calle sin nombre («Continúa por la vía sin nombre»).
                yield "Continúa por " + via;
            }
        };
    }
}

package es.uma.weather.rutas;

import java.util.Map;
import java.util.Set;

/**
 * Convierte las maniobras de OSRM en indicaciones en español, con una tabla por tipo y modificador
 * (https://project-osrm.org/docs/v5.24.0/api/#stepmaneuver-object). Por ejemplo, {@code turn} +
 * {@code left} en «Calle Larios» da «Gira a la izquierda por Calle Larios».
 */
final class TraductorManiobras {

    static final String VIA_SIN_NOMBRE = "Continúa por la vía sin nombre";

    /** Giros: {@code turn}, {@code end of road}, rampas y la salida de una rotonda con giro. */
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

    /** Seguir por la misma vía o una que cambia de nombre: {@code continue}, {@code new name}... */
    private static final Map<String, String> CONTINUACIONES =
            Map.of(
                    "uturn", "Da la vuelta",
                    "sharp right", "Continúa a la derecha",
                    "right", "Continúa a la derecha",
                    "slight right", "Continúa ligeramente a la derecha",
                    "straight", "Sigue recto",
                    "slight left", "Continúa ligeramente a la izquierda",
                    "left", "Continúa a la izquierda",
                    "sharp left", "Continúa a la izquierda");

    /** Bifurcaciones e incorporaciones: hacia qué lado mantenerse. */
    private static final Map<String, String> LADOS =
            Map.of(
                    "sharp right", "a la derecha",
                    "right", "a la derecha",
                    "slight right", "a la derecha",
                    "straight", "recto",
                    "slight left", "a la izquierda",
                    "left", "a la izquierda",
                    "sharp left", "a la izquierda");

    private static final Set<String> TIPOS_GIRO =
            Set.of("turn", "end of road", "on ramp", "off ramp", "roundabout turn");
    private static final Set<String> TIPOS_CONTINUACION =
            Set.of("continue", "new name", "use lane", "notification");
    private static final Set<String> TIPOS_ROTONDA = Set.of("roundabout", "rotary");
    private static final Set<String> TIPOS_SALIDA_ROTONDA =
            Set.of("exit roundabout", "exit rotary");

    private TraductorManiobras() {}

    static Paso traducir(ManiobraOsrm maniobra) {
        String calle = maniobra.calle().isEmpty() ? null : maniobra.calle();
        long distanciaM = Math.round(maniobra.distanciaM());
        if ("arrive".equals(maniobra.tipo())) {
            return new Paso(llegada(maniobra.modificador()), calle, distanciaM);
        }
        String accion = accion(maniobra);
        String instruccion;
        if (calle != null) {
            instruccion = accion + " por " + calle;
        } else if (accion.equals("Sigue recto") || accion.equals("Sigue")) {
            instruccion = VIA_SIN_NOMBRE;
        } else {
            instruccion = accion + " y c" + VIA_SIN_NOMBRE.substring(1);
        }
        return new Paso(instruccion, calle, distanciaM);
    }

    private static String accion(ManiobraOsrm maniobra) {
        String tipo = maniobra.tipo();
        // Map.of no admite buscar null: sin modificador se busca una clave que no existe.
        String modificador = maniobra.modificador() == null ? "" : maniobra.modificador();
        if ("depart".equals(tipo)) {
            return "Sal";
        }
        if (TIPOS_GIRO.contains(tipo)) {
            return GIROS.getOrDefault(modificador, "Gira");
        }
        if (TIPOS_CONTINUACION.contains(tipo)) {
            return CONTINUACIONES.getOrDefault(modificador, "Sigue recto");
        }
        if (TIPOS_ROTONDA.contains(tipo)) {
            Integer salida = maniobra.salida();
            return salida == null
                    ? "Entra en la rotonda"
                    : "En la rotonda, toma la " + salida + ".ª salida";
        }
        if (TIPOS_SALIDA_ROTONDA.contains(tipo)) {
            return "Sal de la rotonda";
        }
        if ("fork".equals(tipo)) {
            return LADOS.containsKey(modificador) && !"straight".equals(modificador)
                    ? "En la bifurcación, mantente " + LADOS.get(modificador)
                    : "En la bifurcación, sigue recto";
        }
        if ("merge".equals(tipo)) {
            return "Incorpórate";
        }
        // Un tipo que OSRM añada en el futuro: se sigue por la vía sin inventar la maniobra.
        return "Sigue";
    }

    private static String llegada(String modificador) {
        if (modificador == null) {
            return "Has llegado a tu destino";
        }
        if (modificador.endsWith("left")) {
            return "Has llegado a tu destino, a la izquierda";
        }
        if (modificador.endsWith("right")) {
            return "Has llegado a tu destino, a la derecha";
        }
        return "Has llegado a tu destino";
    }
}

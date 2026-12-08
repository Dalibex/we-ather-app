package es.uma.weather.rutas;

import es.uma.weather.heatmap.service.HeatmapSnapshot;
import es.uma.weather.heatmap.service.ZoneHeat;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Respuestas de OSRM y mapa de calor de las pruebas.
 *
 * <p>El mapa tiene dos zonas a la misma longitud: una fresca al sur (lat 36,70, calor 10) y una
 * calurosa al norte (lat 36,74, calor 90). Un tramo cuyo punto medio queda por debajo de 36,72 es
 * fresco y uno por encima, caluroso. Las tres alternativas son:
 *
 * <ul>
 *   <li>{@link #CORTA_CALUROSA}: 1000 m, todo por la zona calurosa (exposición 90).
 *   <li>{@link #LARGA_FRESCA}: 1500 m, todo por la zona fresca (exposición 10).
 *   <li>{@link #MEDIA_TEMPLADA}: 1100 m, mitad y mitad (exposición 50). Es la equilibrada: coste
 *       0,5 × 0,2 + 0,5 × 0,5 = 0,35, frente a 0,5 de las otras dos.
 * </ul>
 */
final class RespuestasOsrm {

    static final double LON = -4.42;

    static final HeatmapSnapshot MAPA =
            new HeatmapSnapshot(
                    List.of(
                            new ZoneHeat("Fresca", 36.70, LON, 10),
                            new ZoneHeat("Calurosa", 36.74, LON, 90)),
                    Instant.parse("2026-07-20T11:15:00Z"),
                    Instant.parse("2026-07-20T11:00:00Z"));

    static final String CORTA_CALUROSA =
            ruta(
                    1000,
                    750,
                    new double[][] {{36.73, LON}, {36.74, LON}},
                    paso("depart", null, "Calle Larios", 120),
                    paso("turn", "left", "Calle Granada", 300),
                    paso("new name", "straight", "", 580),
                    paso("arrive", null, "Calle Granada", 0));

    static final String LARGA_FRESCA =
            ruta(
                    1500,
                    1200,
                    new double[][] {{36.70, LON}, {36.71, LON}},
                    paso("depart", null, "Alameda Principal", 700),
                    paso("roundabout", "right", "Avenida de Andalucía", 800, 2),
                    paso("arrive", null, "", 0));

    static final String MEDIA_TEMPLADA =
            ruta(
                    1100,
                    900,
                    new double[][] {{36.71, LON}, {36.72, LON}, {36.73, LON}},
                    paso("depart", null, "Calle Carretería", 600),
                    paso("turn", "right", "Calle Mármoles", 500),
                    paso("arrive", null, "Calle Mármoles", 0));

    private RespuestasOsrm() {}

    /** Las tres alternativas, desordenadas para que la elección no dependa del orden de OSRM. */
    static String tresAlternativas() {
        return conRutas(LARGA_FRESCA, CORTA_CALUROSA, MEDIA_TEMPLADA);
    }

    static String conRutas(String... rutas) {
        return "{\"code\":\"Ok\",\"routes\":[" + String.join(",", rutas) + "],\"waypoints\":[]}";
    }

    /** Una ruta de OSRM; los puntos van como {lat, lon} y se escriben como [lon, lat]. */
    static String ruta(double distancia, double duracion, double[][] puntos, String... pasos) {
        List<String> coordenadas = new ArrayList<>();
        for (double[] punto : puntos) {
            coordenadas.add(String.format(Locale.ROOT, "[%s,%s]", punto[1], punto[0]));
        }
        return String.format(
                Locale.ROOT,
                "{\"distance\":%s,\"duration\":%s,\"weight\":%s,"
                        + "\"geometry\":{\"type\":\"LineString\",\"coordinates\":[%s]},"
                        + "\"legs\":[{\"distance\":%s,\"duration\":%s,\"steps\":[%s]}]}",
                distancia,
                duracion,
                duracion,
                String.join(",", coordenadas),
                distancia,
                duracion,
                String.join(",", pasos));
    }

    static String paso(String tipo, String modificador, String calle, double distancia) {
        return paso(tipo, modificador, calle, distancia, null);
    }

    static String paso(
            String tipo, String modificador, String calle, double distancia, Integer salida) {
        StringBuilder maniobra = new StringBuilder("{\"type\":\"" + tipo + "\"");
        if (modificador != null) {
            maniobra.append(",\"modifier\":\"").append(modificador).append('"');
        }
        if (salida != null) {
            maniobra.append(",\"exit\":").append(salida);
        }
        maniobra.append(",\"location\":[-4.42,36.72]}");
        return String.format(
                Locale.ROOT,
                "{\"distance\":%s,\"duration\":1,\"name\":\"%s\",\"mode\":\"walking\","
                        + "\"maneuver\":%s}",
                distancia,
                calle,
                maniobra);
    }
}

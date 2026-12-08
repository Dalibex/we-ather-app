package es.uma.weather.rutas;

import java.time.Duration;
import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/** Respuestas de OSRM simuladas y configuración para las pruebas del cálculo de rutas. */
final class Osrm {

    /** Punto de la Calle Larios y de la Malagueta: dentro de Málaga. */
    static final Coordenada ORIGEN = new Coordenada(36.7213, -4.4214);

    static final Coordenada DESTINO = new Coordenada(36.7196, -4.4100);

    static final RutasProperties.AreaMalaga AREA =
            new RutasProperties.AreaMalaga(36.65, -4.55, 36.78, -4.33);

    private Osrm() {}

    static RutasProperties properties(String url, Duration timeout) {
        return new RutasProperties(
                new RutasProperties.Osrm(url, timeout), 0.5, Duration.ofSeconds(3), 25, AREA);
    }

    /** Un paso de OSRM en JSON. */
    static String paso(String tipo, String modificador, String calle, double distancia) {
        String mod = modificador == null ? "" : ",\"modifier\":\"" + modificador + "\"";
        return String.format(
                Locale.ROOT,
                "{\"distance\":%.1f,\"duration\":%.1f,\"name\":\"%s\","
                        + "\"maneuver\":{\"type\":\"%s\"%s,\"location\":[-4.42,36.72]}}",
                distancia,
                distancia / 1.4,
                calle,
                tipo,
                mod);
    }

    /**
     * Una ruta de OSRM en JSON.
     *
     * @param puntos pares {lat, lon}
     */
    static String ruta(double distancia, double duracion, double[][] puntos, String... pasos) {
        String coordenadas =
                Arrays.stream(puntos)
                        .map(p -> String.format(Locale.ROOT, "[%.6f,%.6f]", p[1], p[0]))
                        .collect(Collectors.joining(","));
        return String.format(
                Locale.ROOT,
                "{\"distance\":%.1f,\"duration\":%.1f,\"weight\":%.1f,\"weight_name\":\"duration\","
                        + "\"geometry\":{\"type\":\"LineString\",\"coordinates\":[%s]},"
                        + "\"legs\":[{\"distance\":%.1f,\"duration\":%.1f,\"summary\":\"\","
                        + "\"steps\":[%s]}]}",
                distancia,
                duracion,
                duracion,
                coordenadas,
                distancia,
                duracion,
                String.join(",", pasos));
    }

    /** La respuesta completa de OSRM con estas rutas. */
    static String respuesta(String... rutas) {
        return "{\"code\":\"Ok\",\"waypoints\":[],\"routes\":[" + String.join(",", rutas) + "]}";
    }
}

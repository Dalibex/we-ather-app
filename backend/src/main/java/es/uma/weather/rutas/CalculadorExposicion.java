package es.uma.weather.rutas;

import es.uma.weather.heatmap.service.HeatmapSnapshot;
import java.util.List;

/**
 * Índice de exposición al calor de una ruta (RF-5): de 0 (nada) a 100 (máxima), comparable entre
 * rutas.
 *
 * <p>Es la media del calor de los tramos de la geometría ponderada por su longitud. El calor de un
 * tramo es el de la zona del mapa más cercana a su punto medio ({@link HeatmapSnapshot#heatAt}).
 */
final class CalculadorExposicion {

    private static final double RADIO_TIERRA_M = 6_371_000;

    private CalculadorExposicion() {}

    static double exposicion(List<Coordenada> geometria, HeatmapSnapshot mapa) {
        double longitudTotal = 0;
        double calorPonderado = 0;
        for (int i = 0; i + 1 < geometria.size(); i++) {
            Coordenada a = geometria.get(i);
            Coordenada b = geometria.get(i + 1);
            double longitud = distanciaM(a, b);
            if (longitud > 0) {
                double calor = mapa.heatAt((a.lat() + b.lat()) / 2, (a.lon() + b.lon()) / 2);
                calorPonderado += longitud * calor;
                longitudTotal += longitud;
            }
        }
        double indice;
        if (longitudTotal > 0) {
            indice = calorPonderado / longitudTotal;
        } else {
            // Ruta de longitud cero (origen y destino en el mismo punto): el calor de ese punto.
            Coordenada punto = geometria.getFirst();
            indice = mapa.heatAt(punto.lat(), punto.lon());
        }
        return Math.clamp(indice, 0, 100);
    }

    /** Distancia por la fórmula del semiverseno. */
    static double distanciaM(Coordenada a, Coordenada b) {
        double dLat = Math.toRadians(b.lat() - a.lat());
        double dLon = Math.toRadians(b.lon() - a.lon());
        double h =
                Math.sin(dLat / 2) * Math.sin(dLat / 2)
                        + Math.cos(Math.toRadians(a.lat()))
                                * Math.cos(Math.toRadians(b.lat()))
                                * Math.sin(dLon / 2)
                                * Math.sin(dLon / 2);
        return 2 * RADIO_TIERRA_M * Math.asin(Math.min(1, Math.sqrt(h)));
    }
}

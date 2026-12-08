package es.uma.weather.rutas;

import es.uma.weather.heatmap.service.HeatmapSnapshot;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Índice de exposición al calor de una ruta, de 0 (nada) a 100 (máxima): la media del calor del
 * mapa a lo largo de la geometría, ponderada por la longitud de cada tramo. Como es una media, no
 * depende de lo larga que sea la ruta y se puede comparar entre rutas.
 */
@Component
final class CalculadoraExposicion {

    private final double tramoMaximoM;

    @Autowired
    CalculadoraExposicion(RutasProperties properties) {
        this(properties.tramoMaximoExposicionM());
    }

    CalculadoraExposicion(double tramoMaximoM) {
        if (!(tramoMaximoM > 0)) {
            throw new IllegalArgumentException("El tramo máximo debe ser mayor que cero");
        }
        this.tramoMaximoM = tramoMaximoM;
    }

    /**
     * Cada segmento de la geometría se parte en tramos de como mucho {@code tramoMaximoM} metros,
     * para que un segmento largo que cruza varias zonas reparta su longitud entre ellas; cada tramo
     * cuenta con el calor de su punto medio.
     */
    double exposicion(List<Coordenada> geometria, HeatmapSnapshot mapa) {
        if (geometria.isEmpty()) {
            throw new IllegalArgumentException("La geometría necesita al menos un punto");
        }
        double calorPorMetro = 0;
        double longitud = 0;
        for (int i = 1; i < geometria.size(); i++) {
            Coordenada desde = geometria.get(i - 1);
            Coordenada hasta = geometria.get(i);
            double metros = desde.distanciaM(hasta);
            if (metros == 0) {
                continue;
            }
            int tramos = (int) Math.ceil(metros / tramoMaximoM);
            for (int t = 0; t < tramos; t++) {
                Coordenada medio = desde.interpolar(hasta, (t + 0.5) / tramos);
                calorPorMetro += (metros / tramos) * mapa.heatAt(medio.lat(), medio.lon());
            }
            longitud += metros;
        }
        double media =
                longitud == 0
                        ? mapa.heatAt(geometria.get(0).lat(), geometria.get(0).lon())
                        : calorPorMetro / longitud;
        return Math.clamp(media, 0, 100);
    }
}

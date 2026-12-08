package es.uma.weather.rutas;

import es.uma.weather.heatmap.service.HeatmapSnapshot;
import java.util.Optional;

/**
 * De dónde saca el cálculo de rutas el mapa de calor. En la aplicación es {@code
 * HeatmapReader.latest()} dentro de una transacción de solo lectura ({@link RutasConfig}).
 */
@FunctionalInterface
public interface FuenteMapaCalor {

    /** El último mapa de calor generado, o vacío si todavía no hay ninguno. */
    Optional<HeatmapSnapshot> ultimo();
}

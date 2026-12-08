package es.uma.weather.rutas;

/** Todavía no se ha generado ningún mapa de calor: no se puede estimar la exposición. */
public class MapaCalorNoDisponibleException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public MapaCalorNoDisponibleException() {
        super("Todavía no hay ningún mapa de calor generado", null, false, false);
    }
}

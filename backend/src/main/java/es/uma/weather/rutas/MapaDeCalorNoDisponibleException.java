package es.uma.weather.rutas;

/** Todavía no se ha generado ningún mapa de calor, así que no se puede estimar la exposición. */
class MapaDeCalorNoDisponibleException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    MapaDeCalorNoDisponibleException() {
        super("Todavía no hay mapa de calor para estimar la exposición de las rutas");
    }
}

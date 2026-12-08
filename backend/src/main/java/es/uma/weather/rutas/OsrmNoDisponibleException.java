package es.uma.weather.rutas;

/**
 * OSRM no respondió a tiempo, falló o dio una respuesta que no se puede usar: se responde 503
 * (PR-4).
 *
 * <p>El mensaje dice qué pasó sin la URL de la consulta, que lleva las coordenadas, y la excepción
 * no guarda la causa por el mismo motivo (PP-4).
 */
public class OsrmNoDisponibleException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public OsrmNoDisponibleException(String motivo) {
        super(motivo, null, false, false);
    }
}

package es.uma.weather.rutas;

/**
 * OSRM no ha respondido o su respuesta no se entiende. El mensaje nunca lleva la URL de la
 * petición, porque contiene el origen y el destino, y por eso tampoco se guarda la excepción
 * original.
 */
class OsrmNoDisponibleException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    OsrmNoDisponibleException(String mensaje) {
        super(mensaje);
    }
}

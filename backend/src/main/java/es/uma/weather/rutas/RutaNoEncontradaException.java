package es.uma.weather.rutas;

/** OSRM ha respondido, pero no hay ninguna ruta a pie entre el origen y el destino. */
class RutaNoEncontradaException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    RutaNoEncontradaException() {
        super("No hay ninguna ruta a pie entre el origen y el destino");
    }
}

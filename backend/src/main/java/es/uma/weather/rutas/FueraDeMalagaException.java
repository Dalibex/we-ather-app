package es.uma.weather.rutas;

/** El origen o el destino está fuera de Málaga. */
class FueraDeMalagaException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    FueraDeMalagaException(String punto) {
        super(
                "El "
                        + punto
                        + " está fuera de Málaga: WEather solo calcula rutas dentro de la ciudad");
    }
}

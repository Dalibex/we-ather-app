package es.uma.weather.rutas;

/** La petición no es un par de coordenadas válidas dentro de Málaga: se responde 400 (P1). */
public class PeticionInvalidaException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public PeticionInvalidaException(String mensaje) {
        // Sin causa: la de Jackson llevaría un trozo del cuerpo, con las coordenadas (PP-4).
        super(mensaje, null, false, false);
    }
}

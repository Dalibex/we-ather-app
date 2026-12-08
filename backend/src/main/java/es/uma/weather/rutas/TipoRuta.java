package es.uma.weather.rutas;

/** Las tres rutas que se devuelven, en este orden. */
public enum TipoRuta {
    /** La de menor distancia. */
    CORTA,
    /** La de menor exposición al calor. */
    FRESCA,
    /** La de menor coste entre distancia y exposición normalizadas. */
    EQUILIBRADA
}

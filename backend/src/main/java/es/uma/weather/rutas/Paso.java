package es.uma.weather.rutas;

/**
 * Una indicación de la ruta.
 *
 * @param instruccion qué hacer, en español
 * @param calle la vía por la que sigue; vacía si no tiene nombre
 * @param distanciaM metros hasta la siguiente indicación
 */
public record Paso(String instruccion, String calle, long distanciaM) {}

package es.uma.weather.rutas;

/**
 * Una indicación de la ruta.
 *
 * @param instruccion qué hacer, en español
 * @param calle nombre de la vía, o {@code null} si no tiene
 * @param distanciaM metros enteros que se recorren en el paso
 */
record Paso(String instruccion, String calle, long distanciaM) {}

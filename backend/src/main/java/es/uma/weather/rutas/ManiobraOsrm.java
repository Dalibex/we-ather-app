package es.uma.weather.rutas;

/**
 * Un paso de OSRM, con su maniobra.
 *
 * @param tipo tipo de maniobra de OSRM ({@code turn}, {@code arrive}, {@code roundabout}...)
 * @param modificador dirección de la maniobra ({@code left}, {@code straight}...), o {@code null}
 * @param salida número de salida en una rotonda, o {@code null}
 * @param calle nombre de la vía del paso; vacío si no tiene nombre
 * @param distanciaM metros que se recorren en el paso
 */
record ManiobraOsrm(
        String tipo, String modificador, Integer salida, String calle, double distanciaM) {

    ManiobraOsrm {
        calle = calle == null ? "" : calle.strip();
    }
}

package es.uma.weather.rutas;

import java.util.List;

/**
 * Una ruta a pie de las que devuelve OSRM.
 *
 * @param distanciaM longitud en metros
 * @param duracionS duración en segundos
 * @param geometria puntos de la ruta, en orden; al menos uno
 * @param maniobras pasos de la ruta, en el orden de OSRM
 */
record AlternativaOsrm(
        double distanciaM,
        double duracionS,
        List<Coordenada> geometria,
        List<ManiobraOsrm> maniobras) {

    AlternativaOsrm {
        if (geometria.isEmpty()) {
            throw new IllegalArgumentException("Una ruta necesita al menos un punto");
        }
        geometria = List.copyOf(geometria);
        maniobras = List.copyOf(maniobras);
    }
}

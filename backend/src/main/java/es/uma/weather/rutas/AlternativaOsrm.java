package es.uma.weather.rutas;

import java.util.List;

/**
 * Una alternativa a pie tal como la devuelve OSRM.
 *
 * @param distanciaM distancia en metros
 * @param duracionS duración en segundos
 * @param geometria puntos de la línea de la ruta, en orden
 * @param maniobras maniobras de todos los tramos, en el orden de OSRM
 */
public record AlternativaOsrm(
        double distanciaM,
        double duracionS,
        List<Coordenada> geometria,
        List<ManiobraOsrm> maniobras) {

    public AlternativaOsrm {
        geometria = List.copyOf(geometria);
        maniobras = List.copyOf(maniobras);
    }

    /**
     * Un paso de OSRM.
     *
     * @param tipo {@code maneuver.type} (turn, depart, arrive, roundabout...)
     * @param modificador {@code maneuver.modifier} (left, right, straight...), o {@code null}
     * @param salida {@code maneuver.exit} en las rotondas, o {@code null}
     * @param calle nombre de la vía; vacío si no tiene
     * @param distanciaM metros hasta la siguiente maniobra
     */
    public record ManiobraOsrm(
            String tipo, String modificador, Integer salida, String calle, double distanciaM) {}
}

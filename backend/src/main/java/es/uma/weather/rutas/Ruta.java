package es.uma.weather.rutas;

import java.util.List;

/**
 * Una de las tres rutas de la respuesta.
 *
 * @param tipo CORTA, FRESCA o EQUILIBRADA
 * @param distanciaM longitud en metros enteros
 * @param tiempoMin duración en minutos (redondeada, al menos 1 si la ruta tiene longitud)
 * @param exposicion índice de exposición al calor, de 0 (nada) a 100 (máxima)
 * @param pasos indicaciones, en el orden de OSRM
 */
record Ruta(TipoRuta tipo, long distanciaM, long tiempoMin, int exposicion, List<Paso> pasos) {

    Ruta {
        pasos = List.copyOf(pasos);
    }
}

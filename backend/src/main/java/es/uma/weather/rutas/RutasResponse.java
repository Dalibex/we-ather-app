package es.uma.weather.rutas;

import java.util.List;

/** Respuesta de {@code POST /api/rutas}: la ruta corta, la fresca y la equilibrada. */
public record RutasResponse(List<Ruta> rutas) {

    public RutasResponse {
        rutas = List.copyOf(rutas);
    }

    /**
     * @param tipo CORTA, FRESCA o EQUILIBRADA
     * @param distanciaM distancia en metros enteros
     * @param tiempoMin duración en minutos, redondeada
     * @param exposicion índice de exposición al calor de 0 (nada) a 100 (máxima), redondeado
     * @param pasos indicaciones en el orden de OSRM
     */
    public record Ruta(
            TipoRuta tipo, long distanciaM, long tiempoMin, int exposicion, List<Paso> pasos) {

        public Ruta {
            pasos = List.copyOf(pasos);
        }
    }
}

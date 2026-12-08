package es.uma.weather.rutas;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;

/**
 * Elige entre las alternativas de OSRM la ruta corta, la fresca y la equilibrada. Si hay menos de
 * tres alternativas, una misma puede ser varias de ellas. En un empate gana la más corta, y entre
 * dos igual de cortas, la que OSRM devolvió antes.
 */
final class SelectorRutas {

    private SelectorRutas() {}

    /** Una alternativa con su exposición ya calculada (0-100). */
    record Evaluada(AlternativaOsrm alternativa, double exposicion) {

        double distanciaM() {
            return alternativa.distanciaM();
        }
    }

    /**
     * @param pesoDistancia peso de la distancia en el coste de la equilibrada (0-1)
     * @return la alternativa elegida para cada tipo, en el orden de {@link TipoRuta}
     */
    static Map<TipoRuta, Evaluada> elegir(List<Evaluada> alternativas, double pesoDistancia) {
        if (alternativas.isEmpty()) {
            throw new IllegalArgumentException("No hay alternativas entre las que elegir");
        }
        ToDoubleFunction<Evaluada> distancia = normalizada(alternativas, Evaluada::distanciaM);
        ToDoubleFunction<Evaluada> exposicion = normalizada(alternativas, Evaluada::exposicion);
        ToDoubleFunction<Evaluada> coste =
                e ->
                        pesoDistancia * distancia.applyAsDouble(e)
                                + (1 - pesoDistancia) * exposicion.applyAsDouble(e);

        Map<TipoRuta, Evaluada> elegidas = new EnumMap<>(TipoRuta.class);
        elegidas.put(TipoRuta.CORTA, menor(alternativas, Evaluada::distanciaM));
        elegidas.put(TipoRuta.FRESCA, menor(alternativas, Evaluada::exposicion));
        elegidas.put(TipoRuta.EQUILIBRADA, menor(alternativas, coste));
        return elegidas;
    }

    /** La de menor criterio; en un empate, la más corta; si sigue el empate, la primera. */
    private static Evaluada menor(
            List<Evaluada> alternativas, ToDoubleFunction<Evaluada> criterio) {
        Comparator<Evaluada> orden =
                Comparator.comparingDouble(criterio).thenComparingDouble(Evaluada::distanciaM);
        Evaluada mejor = alternativas.get(0);
        for (Evaluada candidata : alternativas) {
            if (orden.compare(candidata, mejor) < 0) {
                mejor = candidata;
            }
        }
        return mejor;
    }

    /** Escala min-max a [0, 1]; si todas valen lo mismo, todas valen 0. */
    private static ToDoubleFunction<Evaluada> normalizada(
            List<Evaluada> alternativas, ToDoubleFunction<Evaluada> valor) {
        double min = alternativas.stream().mapToDouble(valor).min().orElseThrow();
        double max = alternativas.stream().mapToDouble(valor).max().orElseThrow();
        double rango = max - min;
        return e -> rango == 0 ? 0 : (valor.applyAsDouble(e) - min) / rango;
    }
}

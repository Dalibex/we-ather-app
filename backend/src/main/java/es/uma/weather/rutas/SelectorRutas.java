package es.uma.weather.rutas;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;

/**
 * Elige la ruta corta, la fresca y la equilibrada entre las alternativas (RF-6).
 *
 * <p>En un empate gana la más corta; si también empatan en distancia, la que OSRM dio primero. Con
 * menos de tres alternativas una misma alternativa puede ser de varios tipos.
 */
class SelectorRutas {

    /** Una alternativa con su exposición ya calculada. */
    record Evaluada(AlternativaOsrm alternativa, double exposicion) {
        double distanciaM() {
            return alternativa.distanciaM();
        }
    }

    private final double pesoEquilibrada;

    SelectorRutas(double pesoEquilibrada) {
        this.pesoEquilibrada = pesoEquilibrada;
    }

    Map<TipoRuta, Evaluada> elegir(List<Evaluada> alternativas) {
        if (alternativas.isEmpty()) {
            throw new IllegalArgumentException("Hace falta al menos una alternativa");
        }
        Map<TipoRuta, Evaluada> elegidas = new EnumMap<>(TipoRuta.class);
        elegidas.put(TipoRuta.CORTA, menor(alternativas, Evaluada::distanciaM));
        elegidas.put(TipoRuta.FRESCA, menor(alternativas, Evaluada::exposicion));
        elegidas.put(TipoRuta.EQUILIBRADA, menor(alternativas, costeEquilibrado(alternativas)));
        return elegidas;
    }

    /**
     * {@code peso × distancia normalizada + (1 − peso) × exposición normalizada}. Cada magnitud se
     * normaliza entre el mínimo (0) y el máximo (1) de las alternativas; si todas valen lo mismo,
     * la normalizada es 0.
     */
    private ToDoubleFunction<Evaluada> costeEquilibrado(List<Evaluada> alternativas) {
        Rango distancia = Rango.de(alternativas, Evaluada::distanciaM);
        Rango exposicion = Rango.de(alternativas, Evaluada::exposicion);
        return alternativa ->
                pesoEquilibrada * distancia.normalizar(alternativa.distanciaM())
                        + (1 - pesoEquilibrada) * exposicion.normalizar(alternativa.exposicion());
    }

    /** La de menor criterio; en un empate, la más corta; si sigue el empate, la primera. */
    private static Evaluada menor(
            List<Evaluada> alternativas, ToDoubleFunction<Evaluada> criterio) {
        Comparator<Evaluada> orden =
                Comparator.comparingDouble(criterio).thenComparingDouble(Evaluada::distanciaM);
        Evaluada mejor = alternativas.getFirst();
        for (Evaluada alternativa : alternativas) {
            if (orden.compare(alternativa, mejor) < 0) {
                mejor = alternativa;
            }
        }
        return mejor;
    }

    private record Rango(double minimo, double maximo) {

        static Rango de(List<Evaluada> alternativas, ToDoubleFunction<Evaluada> valor) {
            double minimo = Double.POSITIVE_INFINITY;
            double maximo = Double.NEGATIVE_INFINITY;
            for (Evaluada alternativa : alternativas) {
                minimo = Math.min(minimo, valor.applyAsDouble(alternativa));
                maximo = Math.max(maximo, valor.applyAsDouble(alternativa));
            }
            return new Rango(minimo, maximo);
        }

        double normalizar(double valor) {
            return maximo > minimo ? (valor - minimo) / (maximo - minimo) : 0;
        }
    }
}

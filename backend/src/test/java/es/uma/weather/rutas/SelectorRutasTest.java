package es.uma.weather.rutas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("SelectorRutas: elige la ruta corta, la fresca y la equilibrada")
class SelectorRutasTest {

    private static SelectorRutas.Evaluada alternativa(double distanciaM, double exposicion) {
        return new SelectorRutas.Evaluada(
                new AlternativaOsrm(distanciaM, distanciaM / 1.4, List.of(Osrm.ORIGEN), List.of()),
                exposicion);
    }

    private static final SelectorRutas.Evaluada CORTA_CALUROSA = alternativa(1000, 80);
    private static final SelectorRutas.Evaluada LARGA_FRESCA = alternativa(1500, 20);
    private static final SelectorRutas.Evaluada INTERMEDIA = alternativa(1200, 40);

    @Test
    @DisplayName("corta = menor distancia, fresca = menor exposición, equilibrada = menor coste")
    void eligeCadaTipo() {
        Map<TipoRuta, SelectorRutas.Evaluada> elegidas =
                SelectorRutas.elegir(List.of(CORTA_CALUROSA, LARGA_FRESCA, INTERMEDIA), 0.5);

        // Coste con peso 0,5: corta 0,5·0 + 0,5·1 = 0,5; fresca 0,5·1 + 0 = 0,5;
        // intermedia 0,5·0,4 + 0,5·0,33 = 0,37
        assertThat(elegidas)
                .containsExactly(
                        Map.entry(TipoRuta.CORTA, CORTA_CALUROSA),
                        Map.entry(TipoRuta.FRESCA, LARGA_FRESCA),
                        Map.entry(TipoRuta.EQUILIBRADA, INTERMEDIA));
    }

    @Test
    @DisplayName("el peso decide la equilibrada: 1 solo mira la distancia y 0 solo la exposición")
    void pesoConfigurable() {
        List<SelectorRutas.Evaluada> alternativas =
                List.of(CORTA_CALUROSA, LARGA_FRESCA, INTERMEDIA);

        assertThat(SelectorRutas.elegir(alternativas, 1).get(TipoRuta.EQUILIBRADA))
                .isEqualTo(CORTA_CALUROSA);
        assertThat(SelectorRutas.elegir(alternativas, 0).get(TipoRuta.EQUILIBRADA))
                .isEqualTo(LARGA_FRESCA);
    }

    @Test
    @DisplayName("en un empate de exposición gana la más corta")
    void empateDeExposicion() {
        SelectorRutas.Evaluada larga = alternativa(1500, 30);
        SelectorRutas.Evaluada corta = alternativa(1100, 30);

        assertThat(SelectorRutas.elegir(List.of(larga, corta), 0.5).get(TipoRuta.FRESCA))
                .isEqualTo(corta);
    }

    @Test
    @DisplayName("en un empate de coste gana la más corta")
    void empateDeCoste() {
        // Con peso 0,5 las dos cuestan 0,5
        Map<TipoRuta, SelectorRutas.Evaluada> elegidas =
                SelectorRutas.elegir(List.of(LARGA_FRESCA, CORTA_CALUROSA), 0.5);

        assertThat(elegidas.get(TipoRuta.EQUILIBRADA)).isEqualTo(CORTA_CALUROSA);
    }

    @Test
    @DisplayName("entre dos igual de cortas, gana la primera de OSRM")
    void empateDeDistancia() {
        SelectorRutas.Evaluada primera = alternativa(1000, 50);
        SelectorRutas.Evaluada segunda = alternativa(1000, 60);

        assertThat(SelectorRutas.elegir(List.of(primera, segunda), 0.5).get(TipoRuta.CORTA))
                .isEqualTo(primera);
    }

    @Test
    @DisplayName("con una sola alternativa, es a la vez corta, fresca y equilibrada")
    void unaSolaAlternativa() {
        Map<TipoRuta, SelectorRutas.Evaluada> elegidas =
                SelectorRutas.elegir(List.of(INTERMEDIA), 0.5);

        assertThat(elegidas)
                .hasSize(3)
                .allSatisfy((tipo, ruta) -> assertThat(ruta).isEqualTo(INTERMEDIA));
    }

    @Test
    @DisplayName("con dos alternativas, una se repite")
    void dosAlternativas() {
        Map<TipoRuta, SelectorRutas.Evaluada> elegidas =
                SelectorRutas.elegir(List.of(CORTA_CALUROSA, LARGA_FRESCA), 0.5);

        assertThat(elegidas.get(TipoRuta.CORTA)).isEqualTo(CORTA_CALUROSA);
        assertThat(elegidas.get(TipoRuta.FRESCA)).isEqualTo(LARGA_FRESCA);
        assertThat(elegidas.get(TipoRuta.EQUILIBRADA)).isEqualTo(CORTA_CALUROSA);
    }

    @Test
    @DisplayName("sin alternativas no hay nada que elegir")
    void sinAlternativas() {
        assertThatThrownBy(() -> SelectorRutas.elegir(List.of(), 0.5))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

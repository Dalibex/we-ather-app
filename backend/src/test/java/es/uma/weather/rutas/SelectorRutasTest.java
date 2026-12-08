package es.uma.weather.rutas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** RF-6: elección de la ruta corta, la fresca y la equilibrada. */
@DisplayName("SelectorRutas")
class SelectorRutasTest {

    private final SelectorRutas selector = new SelectorRutas(0.5);

    private static SelectorRutas.Evaluada alternativa(double distanciaM, double exposicion) {
        return new SelectorRutas.Evaluada(
                new AlternativaOsrm(
                        distanciaM, 60, List.of(new Coordenada(36.72, -4.42)), List.of()),
                exposicion);
    }

    @Test
    void eligeLaDeMenorDistanciaLaDeMenorExposicionYLaDeMenorCoste() {
        var corta = alternativa(1000, 90);
        var fresca = alternativa(1500, 10);
        var media = alternativa(1100, 50);

        Map<TipoRuta, SelectorRutas.Evaluada> elegidas =
                selector.elegir(List.of(fresca, media, corta));

        assertThat(elegidas.get(TipoRuta.CORTA)).isSameAs(corta);
        assertThat(elegidas.get(TipoRuta.FRESCA)).isSameAs(fresca);
        assertThat(elegidas.get(TipoRuta.EQUILIBRADA)).isSameAs(media);
        assertThat(elegidas.keySet())
                .containsExactly(TipoRuta.CORTA, TipoRuta.FRESCA, TipoRuta.EQUILIBRADA);
    }

    @Test
    void enUnEmpateDeExposicionGanaLaMasCorta() {
        var larga = alternativa(1500, 20);
        var corta = alternativa(1200, 20);

        assertThat(selector.elegir(List.of(larga, corta)).get(TipoRuta.FRESCA)).isSameAs(corta);
    }

    @Test
    void enUnEmpateDeCosteGanaLaMasCorta() {
        var larga = alternativa(1500, 10);
        var corta = alternativa(1000, 90);

        assertThat(selector.elegir(List.of(larga, corta)).get(TipoRuta.EQUILIBRADA))
                .isSameAs(corta);
    }

    @Test
    void enUnEmpateDeDistanciaGanaLaPrimeraDeOsrm() {
        var primera = alternativa(1000, 40);
        var segunda = alternativa(1000, 40);

        assertThat(selector.elegir(List.of(primera, segunda)).get(TipoRuta.CORTA))
                .isSameAs(primera);
    }

    @Test
    void elPesoCambiaLaEquilibrada() {
        var corta = alternativa(1000, 90);
        var fresca = alternativa(1500, 10);
        var media = alternativa(1100, 50);

        assertThat(new SelectorRutas(1).elegir(List.of(fresca, media, corta)))
                .containsEntry(TipoRuta.EQUILIBRADA, corta);
        assertThat(new SelectorRutas(0).elegir(List.of(fresca, media, corta)))
                .containsEntry(TipoRuta.EQUILIBRADA, fresca);
    }

    @Test
    void conUnaSolaAlternativaEsLaDeLosTresTipos() {
        var unica = alternativa(800, 30);

        assertThat(selector.elegir(List.of(unica)).values()).containsOnly(unica).hasSize(3);
    }

    @Test
    void sinAlternativasNoHayEleccion() {
        assertThatThrownBy(() -> selector.elegir(List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

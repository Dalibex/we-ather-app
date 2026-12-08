package es.uma.weather.rutas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import es.uma.weather.heatmap.service.HeatmapSnapshot;
import es.uma.weather.heatmap.service.ZoneHeat;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("CalculadoraExposicion: media del calor a lo largo de la ruta, ponderada por longitud")
class CalculadoraExposicionTest {

    // Dos zonas a la misma latitud: la frontera entre ellas está en la longitud -4.42.
    private static final HeatmapSnapshot MAPA =
            new HeatmapSnapshot(
                    List.of(
                            new ZoneHeat("Fresca", 36.72, -4.44, 20),
                            new ZoneHeat("Calurosa", 36.72, -4.40, 80)),
                    Instant.parse("2026-07-20T11:15:00Z"),
                    Instant.parse("2026-07-20T11:00:00Z"));

    private final CalculadoraExposicion calculadora = new CalculadoraExposicion(25);

    @Test
    @DisplayName("una ruta que solo pasa por la zona fresca tiene su calor")
    void soloZonaFresca() {
        double exposicion =
                calculadora.exposicion(
                        List.of(new Coordenada(36.72, -4.45), new Coordenada(36.72, -4.43)), MAPA);

        assertThat(exposicion).isCloseTo(20, within(1e-9));
    }

    @Test
    @DisplayName("una ruta por zonas frescas tiene menos exposición que otra por zonas calurosas")
    void frescaMenorQueCalurosa() {
        double fresca =
                calculadora.exposicion(
                        List.of(new Coordenada(36.72, -4.45), new Coordenada(36.72, -4.43)), MAPA);
        double calurosa =
                calculadora.exposicion(
                        List.of(new Coordenada(36.72, -4.41), new Coordenada(36.72, -4.39)), MAPA);

        assertThat(fresca).isLessThan(calurosa);
        assertThat(calurosa).isCloseTo(80, within(1e-9));
    }

    @Test
    @DisplayName("cada zona cuenta según los metros de ruta que pasan por ella")
    void ponderaPorLongitud() {
        // 2/3 de la ruta en la zona fresca (de -4.44 a -4.42) y 1/3 en la calurosa: 20·2/3 + 80/3
        double exposicion =
                calculadora.exposicion(
                        List.of(new Coordenada(36.72, -4.44), new Coordenada(36.72, -4.41)), MAPA);

        assertThat(exposicion).isCloseTo(40, within(1.0));
    }

    @Test
    @DisplayName("pesan los metros, no el número de puntos de la geometría")
    void pesanLosMetrosNoLosPuntos() {
        // 5 puntos en 0,002° calurosos y un único segmento de 0,018° fresco: (2·80 + 18·20) / 20
        double exposicion =
                calculadora.exposicion(
                        List.of(
                                new Coordenada(36.72, -4.4180),
                                new Coordenada(36.72, -4.4185),
                                new Coordenada(36.72, -4.4190),
                                new Coordenada(36.72, -4.4195),
                                new Coordenada(36.72, -4.4200),
                                new Coordenada(36.72, -4.4380)),
                        MAPA);

        assertThat(exposicion).isCloseTo(26, within(1.0));
    }

    @Test
    @DisplayName("no depende de la longitud de la ruta: dos rutas por la misma zona valen igual")
    void comparableEntreRutas() {
        double corta =
                calculadora.exposicion(
                        List.of(new Coordenada(36.72, -4.39), new Coordenada(36.72, -4.395)), MAPA);
        double larga =
                calculadora.exposicion(
                        List.of(new Coordenada(36.72, -4.38), new Coordenada(36.72, -4.415)), MAPA);

        assertThat(corta).isCloseTo(larga, within(1e-9));
    }

    @Test
    @DisplayName("una ruta de un solo punto vale el calor de ese punto")
    void unSoloPunto() {
        assertThat(calculadora.exposicion(List.of(new Coordenada(36.72, -4.41)), MAPA))
                .isEqualTo(80);
        assertThat(
                        calculadora.exposicion(
                                List.of(new Coordenada(36.72, -4.45), new Coordenada(36.72, -4.45)),
                                MAPA))
                .isEqualTo(20);
    }

    @Test
    @DisplayName("el índice siempre queda entre 0 y 100")
    void entre0y100() {
        HeatmapSnapshot fueraDeRango =
                new HeatmapSnapshot(
                        List.of(new ZoneHeat("Rara", 36.72, -4.42, 130)),
                        Instant.EPOCH,
                        Instant.EPOCH);

        assertThat(calculadora.exposicion(List.of(new Coordenada(36.72, -4.42)), fueraDeRango))
                .isEqualTo(100);
    }

    @Test
    @DisplayName("rechaza una geometría vacía y un tramo máximo no positivo")
    void datosInvalidos() {
        assertThatThrownBy(() -> calculadora.exposicion(List.of(), MAPA))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CalculadoraExposicion(0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

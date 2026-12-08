package es.uma.weather.rutas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * application.yaml tiene los valores del bloque de requisitos y los parámetros de los patrones P1 y
 * P3 de security-dsm.puml.
 */
@DisplayName("RutasProperties: parámetros del cálculo de rutas")
class RutasPropertiesTest {

    private final RutasProperties propiedades = EntornoRutas.propiedadesDeApplicationYaml();

    RutasPropertiesTest() throws IOException {}

    @Test
    void osrmEsElAlojadoPorWeatherConTimeoutDe2s() {
        assertThat(propiedades.osrm().url()).isEqualTo(URI.create("http://localhost:5000"));
        assertThat(propiedades.osrm().timeout()).isEqualTo(Duration.ofSeconds(2));
    }

    @Test
    void elPesoDeLaEquilibradaEs05YElTiempoMaximo3s() {
        assertThat(propiedades.pesoEquilibrada()).isEqualTo(0.5);
        assertThat(propiedades.tiempoMaximoRespuesta()).isEqualTo(Duration.ofSeconds(3));
    }

    @Test
    void limiteMalagaEsElDelDsm() {
        assertThat(propiedades.limiteMalaga())
                .isEqualTo(new RutasProperties.LimiteMalaga(-4.65, -4.25, 36.60, 36.85));
    }

    @Test
    void limiteDePeticionesEs20Cada60s() {
        assertThat(propiedades.limitePeticiones())
                .isEqualTo(new RutasProperties.LimitePeticiones(20, Duration.ofSeconds(60)));
    }

    @Test
    void rechazaUnTimeoutDeOsrmQueNoCabeEnElTiempoMaximo() {
        assertThatThrownBy(
                        () ->
                                new RutasProperties(
                                        new RutasProperties.Osrm(
                                                URI.create("http://osrm"), Duration.ofSeconds(3)),
                                        0.5,
                                        Duration.ofSeconds(3),
                                        propiedades.limiteMalaga(),
                                        propiedades.limitePeticiones()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rechazaValoresImposibles() {
        assertThatThrownBy(
                        () ->
                                new RutasProperties.Osrm(
                                        URI.create("ftp://osrm"), Duration.ofSeconds(2)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RutasProperties.LimiteMalaga(-4.25, -4.65, 36.60, 36.85))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RutasProperties.LimitePeticiones(0, Duration.ofSeconds(60)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
                        () ->
                                new RutasProperties(
                                        propiedades.osrm(),
                                        1.5,
                                        Duration.ofSeconds(3),
                                        propiedades.limiteMalaga(),
                                        propiedades.limitePeticiones()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

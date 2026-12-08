package es.uma.weather.rutas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("RutasProperties: rechaza una configuración inválida al arrancar")
class RutasPropertiesTest {

    private static final RutasProperties.Osrm OSRM =
            new RutasProperties.Osrm("http://osrm.test", Duration.ofSeconds(2));

    @Test
    void aceptaLosValoresDeApplicationYaml() {
        RutasProperties properties =
                new RutasProperties(OSRM, 0.5, Duration.ofSeconds(3), 25, Osrm.AREA);

        assertThat(properties.pesoEquilibrada()).isEqualTo(0.5);
        assertThat(properties.areaMalaga().contiene(Osrm.ORIGEN)).isTrue();
        assertThat(properties.areaMalaga().contiene(new Coordenada(40.4168, -3.7038))).isFalse();
    }

    @Test
    void rechazaValoresInvalidos() {
        Duration tres = Duration.ofSeconds(3);
        assertThatThrownBy(() -> new RutasProperties(null, 0.5, tres, 25, Osrm.AREA))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RutasProperties(OSRM, 1.5, tres, 25, Osrm.AREA))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RutasProperties(OSRM, 0.5, null, 25, Osrm.AREA))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
                        () -> new RutasProperties(OSRM, 0.5, Duration.ofSeconds(1), 25, Osrm.AREA))
                .hasMessageContaining("timeout de OSRM");
        assertThatThrownBy(() -> new RutasProperties(OSRM, 0.5, tres, 0, Osrm.AREA))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RutasProperties(OSRM, 0.5, tres, 25, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RutasProperties.Osrm(" ", Duration.ofSeconds(2)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RutasProperties.Osrm("http://osrm.test", Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RutasProperties.AreaMalaga(36.78, -4.55, 36.65, -4.33))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

package es.uma.weather.rutas;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("TraductorManiobras: convierte las maniobras de OSRM en indicaciones en español")
class TraductorManiobrasTest {

    @ParameterizedTest(name = "{0} {1} → «{2}»")
    @CsvSource(
            delimiter = '|',
            nullValues = "-",
            textBlock =
                    """
                    depart          | -            | Sal por Calle Larios
                    turn            | left         | Gira a la izquierda por Calle Larios
                    turn            | right        | Gira a la derecha por Calle Larios
                    turn            | slight left  | Gira ligeramente a la izquierda por Calle Larios
                    turn            | slight right | Gira ligeramente a la derecha por Calle Larios
                    turn            | sharp left   | Gira bruscamente a la izquierda por Calle Larios
                    turn            | sharp right  | Gira bruscamente a la derecha por Calle Larios
                    turn            | straight     | Sigue recto por Calle Larios
                    turn            | uturn        | Da la vuelta por Calle Larios
                    end of road     | left         | Gira a la izquierda por Calle Larios
                    continue        | straight     | Sigue recto por Calle Larios
                    continue        | left         | Continúa a la izquierda por Calle Larios
                    new name        | straight     | Sigue recto por Calle Larios
                    new name        | -            | Sigue recto por Calle Larios
                    fork            | slight right | En la bifurcación, mantente a la derecha por Calle Larios
                    fork            | straight     | En la bifurcación, sigue recto por Calle Larios
                    merge           | slight left  | Incorpórate por Calle Larios
                    roundabout      | right        | Entra en la rotonda por Calle Larios
                    exit roundabout | right        | Sal de la rotonda por Calle Larios
                    exit rotary     | right        | Sal de la rotonda por Calle Larios
                    arrive          | -            | Has llegado a tu destino
                    arrive          | left         | Has llegado a tu destino, a la izquierda
                    arrive          | right        | Has llegado a tu destino, a la derecha
                    tipo-nuevo      | left         | Sigue por Calle Larios
                    """)
    void traduceCadaTipoYModificador(String tipo, String modificador, String instruccion) {
        Paso paso =
                TraductorManiobras.traducir(
                        new ManiobraOsrm(tipo, modificador, null, "Calle Larios", 12.6));

        assertThat(paso).isEqualTo(new Paso(instruccion, "Calle Larios", 13));
    }

    @Test
    @DisplayName("en una rotonda dice qué salida tomar")
    void salidaDeRotonda() {
        Paso paso =
                TraductorManiobras.traducir(
                        new ManiobraOsrm("roundabout", "right", 2, "Avenida de Andalucía", 80));

        assertThat(paso.instruccion())
                .isEqualTo("En la rotonda, toma la 2.ª salida por Avenida de Andalucía");
    }

    @Test
    @DisplayName("una calle sin nombre usa «Continúa por la vía sin nombre»")
    void calleSinNombre() {
        Paso paso =
                TraductorManiobras.traducir(new ManiobraOsrm("continue", "straight", null, "", 40));

        assertThat(paso).isEqualTo(new Paso("Continúa por la vía sin nombre", null, 40));
    }

    @Test
    @DisplayName("un giro hacia una calle sin nombre mantiene el giro")
    void giroHaciaCalleSinNombre() {
        Paso paso = TraductorManiobras.traducir(new ManiobraOsrm("turn", "left", null, "  ", 40));

        assertThat(paso.instruccion())
                .isEqualTo("Gira a la izquierda y continúa por la vía sin nombre");
        assertThat(paso.calle()).isNull();
    }
}

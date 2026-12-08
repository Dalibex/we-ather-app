package es.uma.weather.rutas;

import static org.assertj.core.api.Assertions.assertThat;

import es.uma.weather.rutas.AlternativaOsrm.ManiobraOsrm;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** RF-8: tabla de traducción de las maniobras de OSRM. */
@DisplayName("TraductorManiobras")
class TraductorManiobrasTest {

    private static String instruccion(String tipo, String modificador, String calle) {
        return TraductorManiobras.paso(new ManiobraOsrm(tipo, modificador, null, calle, 10))
                .instruccion();
    }

    @ParameterizedTest(name = "{0} {1} → {2}")
    @CsvSource(
            delimiter = '|',
            nullValues = "-",
            value = {
                "turn         | left         | Gira a la izquierda por Calle Larios",
                "turn         | right        | Gira a la derecha por Calle Larios",
                "turn         | slight left  | Gira ligeramente a la izquierda por Calle Larios",
                "turn         | slight right | Gira ligeramente a la derecha por Calle Larios",
                "turn         | sharp left   | Gira bruscamente a la izquierda por Calle Larios",
                "turn         | sharp right  | Gira bruscamente a la derecha por Calle Larios",
                "turn         | uturn        | Da la vuelta por Calle Larios",
                "turn         | straight     | Sigue recto por Calle Larios",
                "continue     | straight     | Sigue recto por Calle Larios",
                "continue     | left         | Gira a la izquierda por Calle Larios",
                "end of road  | right        | Gira a la derecha por Calle Larios",
                "fork         | slight left  | Gira ligeramente a la izquierda por Calle Larios",
                "new name     | straight     | Continúa por Calle Larios",
                "new name     | -            | Continúa por Calle Larios",
                "depart       | -            | Empieza a caminar por Calle Larios",
                "arrive       | -            | Has llegado a tu destino",
                "arrive       | left         | Has llegado a tu destino",
                "roundabout   | -            | Entra en la rotonda y sal por Calle Larios",
                "exit roundabout | right     | Sal de la rotonda por Calle Larios",
                "roundabout turn | left      | En la rotonda, gira a la izquierda por Calle Larios",
                "notification | straight     | Continúa por Calle Larios",
                "tipo-nuevo   | left         | Continúa por Calle Larios",
                "turn         | -            | Continúa por Calle Larios",
            })
    void traduceTiposYModificadores(String tipo, String modificador, String esperada) {
        assertThat(instruccion(tipo, modificador, "Calle Larios")).isEqualTo(esperada);
    }

    @Test
    void rotondaConSalida() {
        Paso paso =
                TraductorManiobras.paso(
                        new ManiobraOsrm("rotary", "right", 3, "Paseo del Parque", 85.6));

        assertThat(paso.instruccion())
                .isEqualTo("En la rotonda, toma la 3.ª salida por Paseo del Parque");
        assertThat(paso.distanciaM()).isEqualTo(86);
    }

    @Test
    void unaCalleSinNombreUsaContinuaPorLaViaSinNombre() {
        assertThat(instruccion("new name", "straight", ""))
                .isEqualTo("Continúa por la vía sin nombre");
        assertThat(instruccion("continue", "straight", "  "))
                .isEqualTo("Continúa por la vía sin nombre");
        assertThat(instruccion("turn", "straight", null))
                .isEqualTo("Continúa por la vía sin nombre");
        assertThat(TraductorManiobras.paso(new ManiobraOsrm("new name", null, null, "", 5)).calle())
                .isEmpty();
    }

    @Test
    void unGiroHaciaUnaCalleSinNombreConservaLaDireccion() {
        assertThat(instruccion("turn", "left", ""))
                .isEqualTo("Gira a la izquierda por la vía sin nombre");
    }

    @Test
    void mantieneElOrdenYRedondeaLaDistancia() {
        List<Paso> pasos =
                TraductorManiobras.pasos(
                        List.of(
                                new ManiobraOsrm("depart", null, null, "A", 10.4),
                                new ManiobraOsrm("turn", "right", null, "B", 20.5),
                                new ManiobraOsrm("arrive", null, null, "B", 0)));

        assertThat(pasos).extracting(Paso::calle).containsExactly("A", "B", "B");
        assertThat(pasos).extracting(Paso::distanciaM).containsExactly(10L, 21L, 0L);
    }
}

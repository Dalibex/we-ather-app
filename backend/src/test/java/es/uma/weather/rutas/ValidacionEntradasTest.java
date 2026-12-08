package es.uma.weather.rutas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * P1 Validación de entradas (security-dsm.puml): pruebas TV-1 a TV-5.
 *
 * <p>Cada rechazo comprueba, además del 400, que la petición no llegó a OSRM ni al mapa de calor
 * (PV-3): la prueba falla si OSRM recibe la llamada aunque el código de estado sea el correcto.
 */
@DisplayName("P1 Validación de entradas de POST /api/rutas")
class ValidacionEntradasTest {

    // Sevilla y Granada: fuera de LIMITE_MALAGA.
    private static final double SEVILLA_LAT = 37.389123;
    private static final double SEVILLA_LON = -5.984456;
    private static final double GRANADA_LAT = 37.177336;
    private static final double GRANADA_LON = -3.598557;

    private final EntornoRutas entorno = new EntornoRutas().conTresAlternativas(1);

    ValidacionEntradasTest() throws IOException {}

    @AfterEach
    void cerrar() throws IOException {
        entorno.close();
    }

    private ResultActions pedir(String cuerpo) throws Exception {
        return entorno.mvc.perform(
                post("/api/rutas").contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private void assertNoLlegoAOsrmNiAlMapa() {
        assertThat(entorno.osrm.getRequestCount()).as("llamadas a OSRM").isZero();
        assertThat(entorno.lecturasMapa).as("lecturas del mapa de calor").hasValue(0);
    }

    @Test
    @DisplayName("TV-1: origen y destino válidos en Málaga → 200 con tres rutas según el contrato")
    void TV1_origenYDestinoValidosEnMalaga_devuelve200ConTresRutasSegunElContrato()
            throws Exception {
        pedir(EntornoRutas.cuerpoValido())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rutas.length()").value(3))
                .andExpect(jsonPath("$.rutas[0].tipo").value("CORTA"))
                .andExpect(jsonPath("$.rutas[1].tipo").value("FRESCA"))
                .andExpect(jsonPath("$.rutas[2].tipo").value("EQUILIBRADA"))
                .andExpect(jsonPath("$.rutas[*].distanciaM").isNotEmpty())
                .andExpect(jsonPath("$.rutas[*].tiempoMin").isNotEmpty())
                .andExpect(jsonPath("$.rutas[*].exposicion").isNotEmpty())
                .andExpect(jsonPath("$.rutas[0].pasos[0].instruccion").isString())
                .andExpect(jsonPath("$.rutas[0].pasos[0].calle").isString())
                .andExpect(jsonPath("$.rutas[0].pasos[0].distanciaM").isNumber());
        // Las coordenadas válidas sí se calculan: llegan a OSRM y se lee el mapa de calor.
        assertThat(entorno.osrm.getRequestCount()).isEqualTo(1);
        assertThat(entorno.lecturasMapa).hasValue(1);
    }

    @Test
    @DisplayName("TV-1: los bordes de LIMITE_MALAGA están dentro")
    void TV1_puntosEnElBordeDelLimite_seAtienden() throws Exception {
        pedir(EntornoRutas.cuerpo(36.60, -4.65, 36.85, -4.25)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("TV-2: origen fuera de Málaga (Sevilla) → 400 y OSRM no recibe ninguna llamada")
    void TV2_origenFueraDeMalaga_devuelve400SinLlamarAOsrm() throws Exception {
        pedir(EntornoRutas.cuerpo(SEVILLA_LAT, SEVILLA_LON, 36.7196, -4.4100))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(
                        jsonPath("$.mensaje").value(ValidadorPeticionRuta.MENSAJE_FUERA_DE_MALAGA));
        assertNoLlegoAOsrmNiAlMapa();
    }

    @Test
    @DisplayName("TV-3: destino fuera de Málaga (Granada) → 400 y OSRM no recibe ninguna llamada")
    void TV3_destinoFueraDeMalaga_devuelve400SinLlamarAOsrm() throws Exception {
        pedir(EntornoRutas.cuerpo(36.7213, -4.4214, GRANADA_LAT, GRANADA_LON))
                .andExpect(status().isBadRequest())
                .andExpect(
                        jsonPath("$.mensaje").value(ValidadorPeticionRuta.MENSAJE_FUERA_DE_MALAGA));
        assertNoLlegoAOsrmNiAlMapa();
    }

    @Test
    @DisplayName("TV-3: destino justo fuera del borde norte → 400 sin llamar a OSRM")
    void TV3_destinoJustoFueraDelBorde_devuelve400SinLlamarAOsrm() throws Exception {
        pedir(EntornoRutas.cuerpo(36.7213, -4.4214, 36.850001, -4.4100))
                .andExpect(status().isBadRequest());
        assertNoLlegoAOsrmNiAlMapa();
    }

    static Stream<Arguments> cuerposMalFormados() {
        return Stream.of(
                Arguments.of("falta el destino", "{\"origen\":{\"lat\":36.7213,\"lon\":-4.4214}}"),
                Arguments.of(
                        "lat no numérica",
                        "{\"origen\":{\"lat\":\"abc\",\"lon\":-4.4214},"
                                + "\"destino\":{\"lat\":36.7196,\"lon\":-4.4100}}"),
                Arguments.of(
                        "lat numérica escrita como texto",
                        "{\"origen\":{\"lat\":\"36.7213\",\"lon\":-4.4214},"
                                + "\"destino\":{\"lat\":36.7196,\"lon\":-4.4100}}"),
                Arguments.of(
                        "lat null",
                        "{\"origen\":{\"lat\":null,\"lon\":-4.4214},"
                                + "\"destino\":{\"lat\":36.7196,\"lon\":-4.4100}}"),
                Arguments.of(
                        "lon NaN",
                        "{\"origen\":{\"lat\":36.7213,\"lon\":NaN},"
                                + "\"destino\":{\"lat\":36.7196,\"lon\":-4.4100}}"),
                Arguments.of(
                        "lat infinita (1e400)",
                        "{\"origen\":{\"lat\":1e400,\"lon\":-4.4214},"
                                + "\"destino\":{\"lat\":36.7196,\"lon\":-4.4100}}"),
                Arguments.of(
                        "falta lon",
                        "{\"origen\":{\"lat\":36.7213},"
                                + "\"destino\":{\"lat\":36.7196,\"lon\":-4.4100}}"),
                Arguments.of(
                        "origen no es un objeto",
                        "{\"origen\":[36.7213,-4.4214],"
                                + "\"destino\":{\"lat\":36.7196,\"lon\":-4.4100}}"),
                Arguments.of("JSON mal formado", "{\"origen\":{\"lat\":36.7213,"),
                Arguments.of("cuerpo que no es un objeto", "[1,2,3]"),
                Arguments.of("cuerpo vacío", ""));
    }

    @ParameterizedTest(name = "TV-4: {0} → 400 sin llamar a OSRM")
    @MethodSource("cuerposMalFormados")
    void TV4_cuerpoMalFormado_devuelve400SinLlamarAOsrm(String caso, String cuerpo)
            throws Exception {
        pedir(cuerpo)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.mensaje").isNotEmpty());
        assertNoLlegoAOsrmNiAlMapa();
    }

    @Test
    @DisplayName("TV-4: sin cuerpo → 400 sin llamar a OSRM")
    void TV4_sinCuerpo_devuelve400SinLlamarAOsrm() throws Exception {
        entorno.mvc.perform(post("/api/rutas")).andExpect(status().isBadRequest());
        assertNoLlegoAOsrmNiAlMapa();
    }

    static Stream<Arguments> respuestasDeError() {
        return Stream.of(
                Arguments.of(
                        "TV-2 origen en Sevilla",
                        EntornoRutas.cuerpo(SEVILLA_LAT, SEVILLA_LON, 36.719612, -4.410034)),
                Arguments.of(
                        "TV-4 lat no numérica",
                        "{\"origen\":{\"lat\":\"x36.721377\",\"lon\":-4.421488},"
                                + "\"destino\":{\"lat\":36.719612,\"lon\":-4.410034}}"),
                Arguments.of(
                        "TV-4 JSON mal formado",
                        "{\"origen\":{\"lat\":36.721377,\"lon\":-4.421488},\"destino\":"),
                Arguments.of(
                        "TV-4 falta el destino",
                        "{\"origen\":{\"lat\":36.721377,\"lon\":-4.421488}}"));
    }

    @ParameterizedTest(name = "TV-5: el 400 de «{0}» no expone detalles internos ni coordenadas")
    @MethodSource("respuestasDeError")
    void TV5_respuestaDeError_noExponeTrazasClasesUrlDeOsrmNiCoordenadas(String caso, String cuerpo)
            throws Exception {
        String respuesta =
                pedir(cuerpo)
                        .andExpect(status().isBadRequest())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();

        assertThat(respuesta)
                // Trazas y nombres de clases
                .doesNotContain("Exception")
                .doesNotContain("\tat ")
                .doesNotContain("java.")
                .doesNotContain("tools.jackson")
                .doesNotContain("es.uma")
                .doesNotContainIgnoringCase("jackson")
                // URL de OSRM
                .doesNotContain(entorno.osrm.getHostName() + ":" + entorno.osrm.getPort())
                .doesNotContain("/route/v1")
                // Coordenadas enviadas
                .doesNotContain(Double.toString(SEVILLA_LAT))
                .doesNotContain(Double.toString(SEVILLA_LON))
                .doesNotContain("36.721377")
                .doesNotContain("-4.421488")
                .doesNotContain("36.719612")
                .doesNotContain("-4.410034");
        assertNoLlegoAOsrmNiAlMapa();
    }
}

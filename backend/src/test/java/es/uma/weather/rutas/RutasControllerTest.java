package es.uma.weather.rutas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import es.uma.weather.heatmap.service.HeatmapReader;
import es.uma.weather.heatmap.service.HeatmapSnapshot;
import es.uma.weather.heatmap.service.ZoneHeat;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

/**
 * POST /api/rutas de principio a fin, con OSRM simulado por MockWebServer y un mapa de calor con
 * una zona fresca al norte y una calurosa al sur del centro de Málaga.
 */
@ExtendWith(OutputCaptureExtension.class)
@DisplayName("POST /api/rutas")
class RutasControllerTest {

    private static final String PETICION =
            """
            {"origen": {"lat": 36.7213, "lon": -4.4214}, "destino": {"lat": 36.7196, "lon": -4.4100}}
            """;

    private static final HeatmapSnapshot MAPA =
            new HeatmapSnapshot(
                    List.of(
                            new ZoneHeat("Norte con sombra", 36.7250, -4.4160, 15),
                            new ZoneHeat("Sur al sol", 36.7160, -4.4160, 85)),
                    Instant.parse("2026-07-20T11:15:00Z"),
                    Instant.parse("2026-07-20T11:00:00Z"));

    // La más corta va por el sur (al sol), la más larga por el norte (a la sombra) y la intermedia
    // en línea recta.
    private static final String POR_EL_SUR =
            Osrm.ruta(
                    1000.4,
                    720,
                    new double[][] {{36.7213, -4.4214}, {36.7175, -4.4160}, {36.7196, -4.4100}},
                    Osrm.paso("depart", null, "Calle Larios", 300.2),
                    Osrm.paso("turn", "left", "Alameda Principal", 700.2),
                    Osrm.paso("arrive", null, "", 0));
    private static final String POR_EL_NORTE =
            Osrm.ruta(
                    1400,
                    1000,
                    new double[][] {{36.7213, -4.4214}, {36.7245, -4.4160}, {36.7196, -4.4100}},
                    Osrm.paso("depart", null, "Calle Larios", 600),
                    Osrm.paso("turn", "right", "", 800),
                    Osrm.paso("arrive", "left", "", 0));
    private static final String RECTA =
            Osrm.ruta(
                    1150,
                    830,
                    new double[][] {{36.7213, -4.4214}, {36.7196, -4.4100}},
                    Osrm.paso("depart", null, "Calle Larios", 1150),
                    Osrm.paso("arrive", null, "", 0));

    // MockWebServer registra cada petición (con su URL) por java.util.logging: se silencia para
    // comprobar que los logs de la aplicación no llevan el origen ni el destino.
    private static final java.util.logging.Logger LOG_MOCKWEBSERVER =
            java.util.logging.Logger.getLogger(MockWebServer.class.getName());

    private MockWebServer osrm;
    private HeatmapReader mapas;
    private MockMvc mvc;

    @BeforeEach
    void arrancar() throws IOException {
        LOG_MOCKWEBSERVER.setLevel(Level.OFF);
        osrm = new MockWebServer();
        osrm.start();
        RutasProperties properties =
                Osrm.properties(osrm.url("/").toString(), Duration.ofSeconds(2));
        mapas = mock(HeatmapReader.class);
        when(mapas.latest()).thenReturn(Optional.of(MAPA));
        ServicioRutas servicio =
                new ServicioRutas(
                        new OsrmCliente(
                                RestClient.builder(), JsonMapper.builder().build(), properties),
                        mapas,
                        new CalculadoraExposicion(properties),
                        properties);
        mvc =
                MockMvcBuilders.standaloneSetup(new RutasController(servicio))
                        .setControllerAdvice(new RutasControllerAdvice())
                        .build();
    }

    @AfterEach
    void parar() throws IOException {
        osrm.shutdown();
    }

    private void osrmResponde(String... rutas) {
        osrm.enqueue(
                new MockResponse()
                        .setHeader("Content-Type", "application/json")
                        .setBody(Osrm.respuesta(rutas)));
    }

    private ResultActions pedir(String cuerpo) throws Exception {
        return mvc.perform(
                post("/api/rutas").contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    @Test
    @DisplayName("devuelve la ruta corta, la fresca y la equilibrada con el formato del contrato")
    void devuelveLasTresRutas() throws Exception {
        osrmResponde(POR_EL_SUR, POR_EL_NORTE, RECTA);

        String json =
                pedir(PETICION)
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.rutas", hasSize(3)))
                        .andExpect(jsonPath("$.rutas[0].tipo").value("CORTA"))
                        .andExpect(jsonPath("$.rutas[0].distanciaM").value(1000))
                        .andExpect(jsonPath("$.rutas[0].tiempoMin").value(12))
                        .andExpect(jsonPath("$.rutas[0].pasos", hasSize(3)))
                        .andExpect(
                                jsonPath("$.rutas[0].pasos[0].instruccion")
                                        .value("Sal por Calle Larios"))
                        .andExpect(jsonPath("$.rutas[0].pasos[0].calle").value("Calle Larios"))
                        .andExpect(jsonPath("$.rutas[0].pasos[0].distanciaM").value(300))
                        .andExpect(
                                jsonPath("$.rutas[0].pasos[1].instruccion")
                                        .value("Gira a la izquierda por Alameda Principal"))
                        .andExpect(
                                jsonPath("$.rutas[0].pasos[2].instruccion")
                                        .value("Has llegado a tu destino"))
                        .andExpect(jsonPath("$.rutas[1].tipo").value("FRESCA"))
                        .andExpect(jsonPath("$.rutas[1].distanciaM").value(1400))
                        .andExpect(jsonPath("$.rutas[1].tiempoMin").value(17))
                        .andExpect(
                                jsonPath("$.rutas[1].pasos[1].instruccion")
                                        .value(
                                                "Gira a la derecha y continúa por la vía sin"
                                                        + " nombre"))
                        .andExpect(jsonPath("$.rutas[2].tipo").value("EQUILIBRADA"))
                        .andExpect(jsonPath("$.rutas[2].distanciaM").value(1150))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();

        int corta = JsonPath.read(json, "$.rutas[0].exposicion");
        int fresca = JsonPath.read(json, "$.rutas[1].exposicion");
        int equilibrada = JsonPath.read(json, "$.rutas[2].exposicion");
        assertThat(List.of(corta, fresca, equilibrada))
                .allSatisfy(e -> assertThat(e).isBetween(0, 100));
        assertThat(fresca).isLessThan(equilibrada);
        assertThat(equilibrada).isLessThan(corta);
    }

    @Test
    @DisplayName("con una sola alternativa, la repite como corta, fresca y equilibrada")
    void unaSolaAlternativa() throws Exception {
        osrmResponde(RECTA);

        pedir(PETICION)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rutas[*].tipo", contains("CORTA", "FRESCA", "EQUILIBRADA")))
                .andExpect(jsonPath("$.rutas[*].distanciaM", contains(1150, 1150, 1150)));
    }

    @Test
    @DisplayName("responde en menos de 3 s")
    void respondeEnMenosDe3Segundos() throws Exception {
        osrmResponde(POR_EL_SUR, POR_EL_NORTE, RECTA);

        long inicio = System.nanoTime();
        pedir(PETICION).andExpect(status().isOk());

        assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(Duration.ofSeconds(3));
    }

    @Test
    @DisplayName("un origen fuera de Málaga da 400 sin llamar a OSRM")
    void origenFueraDeMalaga() throws Exception {
        pedir(
                        """
                        {"origen": {"lat": 40.4168, "lon": -3.7038}, "destino": {"lat": 36.7196, "lon": -4.4100}}
                        """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("FUERA_DE_MALAGA"))
                .andExpect(
                        jsonPath("$.mensaje").value(containsString("origen está fuera de Málaga")));

        assertThat(osrm.getRequestCount()).isZero();
    }

    @Test
    @DisplayName("un destino fuera de Málaga da 400")
    void destinoFueraDeMalaga() throws Exception {
        pedir(
                        """
                        {"origen": {"lat": 36.7213, "lon": -4.4214}, "destino": {"lat": 36.8340, "lon": -4.7000}}
                        """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("FUERA_DE_MALAGA"))
                .andExpect(
                        jsonPath("$.mensaje")
                                .value(containsString("destino está fuera de Málaga")));
    }

    @Test
    @DisplayName("sin origen, sin longitud o con coordenadas imposibles da 400")
    void datosIncompletos() throws Exception {
        pedir("{\"destino\": {\"lat\": 36.7196, \"lon\": -4.4100}}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"));
        pedir("{\"origen\": {\"lat\": 36.7213}, \"destino\": {\"lat\": 36.7196, \"lon\": -4.41}}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value(containsString("origen")));
        pedir(
                        "{\"origen\": {\"lat\": 136.7, \"lon\": -4.42}, \"destino\": {\"lat\": 36.71, \"lon\": -4.41}}")
                .andExpect(status().isBadRequest());
        pedir("{")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"));
    }

    @Test
    @DisplayName("si OSRM no responde, da 503 en menos de 3 s")
    void osrmCaido() throws Exception {
        osrm.shutdown();

        long inicio = System.nanoTime();
        pedir(PETICION)
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("CALCULO_NO_DISPONIBLE"));
        assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(Duration.ofSeconds(3));
    }

    @Test
    @DisplayName("si OSRM se cuelga, corta a los 2 s y da 503 antes de 3 s")
    void osrmColgado() throws Exception {
        osrm.enqueue(new MockResponse().setBody("{}").setHeadersDelay(3, TimeUnit.SECONDS));

        long inicio = System.nanoTime();
        pedir(PETICION).andExpect(status().isServiceUnavailable());
        assertThat(Duration.ofNanos(System.nanoTime() - inicio))
                .isGreaterThanOrEqualTo(Duration.ofMillis(1900))
                .isLessThan(Duration.ofSeconds(3));
    }

    @Test
    @DisplayName("si OSRM no encuentra ruta a pie, da 422")
    void sinRuta() throws Exception {
        osrm.enqueue(new MockResponse().setResponseCode(400).setBody("{\"code\":\"NoRoute\"}"));

        pedir(PETICION)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("RUTA_NO_ENCONTRADA"));
    }

    @Test
    @DisplayName("sin mapa de calor todavía, da 503 sin llamar a OSRM")
    void sinMapaDeCalor() throws Exception {
        when(mapas.latest()).thenReturn(Optional.empty());

        pedir(PETICION)
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("MAPA_NO_DISPONIBLE"));
        assertThat(osrm.getRequestCount()).isZero();
    }

    @Test
    @DisplayName("ni el origen ni el destino aparecen en los logs, tampoco cuando OSRM falla")
    void noRegistraLasCoordenadas(CapturedOutput salida) throws Exception {
        osrmResponde(POR_EL_SUR, POR_EL_NORTE, RECTA);
        pedir(PETICION).andExpect(status().isOk());
        osrm.enqueue(new MockResponse().setResponseCode(500));
        pedir(PETICION).andExpect(status().isServiceUnavailable());
        osrm.shutdown();
        pedir(PETICION).andExpect(status().isServiceUnavailable());

        assertThat(salida.getAll())
                .contains("No se pudieron calcular las rutas")
                .doesNotContain("36.7213", "4.4214", "36.7196", "4.41", "36.72");
    }
}

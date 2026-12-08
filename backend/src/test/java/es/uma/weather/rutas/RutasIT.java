package es.uma.weather.rutas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import es.uma.weather.TestcontainersConfiguration;
import java.io.IOException;
import java.time.OffsetDateTime;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * POST /api/rutas con la aplicación completa: seguridad, configuración de application.yaml y el
 * mapa de calor leído de PostGIS. OSRM se simula con MockWebServer.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@DisplayName("POST /api/rutas con la aplicación completa")
class RutasIT {

    private static final MockWebServer OSRM = new MockWebServer();

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private RutasProperties properties;

    @DynamicPropertySource
    static void osrm(DynamicPropertyRegistry registry) throws IOException {
        OSRM.start();
        registry.add("weather.rutas.osrm.url", () -> OSRM.url("/").toString());
    }

    @AfterAll
    static void pararOsrm() throws IOException {
        OSRM.shutdown();
    }

    @BeforeEach
    void mapaDeCalor() {
        jdbcTemplate.update("DELETE FROM zone_heat");
        OffsetDateTime ahora = OffsetDateTime.now();
        jdbcTemplate.update(
                """
                INSERT INTO zone_heat (zone_name, latitude, longitude, heat_score, observed_at,
                                       generated_at)
                VALUES ('Centro', 36.7213, -4.4214, 70, ?, ?), ('Malagueta', 36.7196, -4.4100, 30, ?, ?)
                """,
                ahora,
                ahora,
                ahora,
                ahora);
    }

    @Test
    @DisplayName("se usa sin cuenta ni sesión y calcula las rutas con el último mapa de calor")
    void calculaLasRutasSinSesion() throws Exception {
        OSRM.enqueue(
                new MockResponse()
                        .setHeader("Content-Type", "application/json")
                        .setBody(
                                Osrm.respuesta(
                                        Osrm.ruta(
                                                1250,
                                                900,
                                                new double[][] {
                                                    {36.7213, -4.4214}, {36.7196, -4.4100}
                                                },
                                                Osrm.paso("depart", null, "Calle Larios", 1250),
                                                Osrm.paso("arrive", null, "", 0)))));

        mvc.perform(
                        post("/api/rutas")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"origen": {"lat": 36.7213, "lon": -4.4214},
                                         "destino": {"lat": 36.7196, "lon": -4.4100}}
                                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rutas[*].tipo", contains("CORTA", "FRESCA", "EQUILIBRADA")))
                .andExpect(jsonPath("$.rutas[0].distanciaM").value(1250))
                .andExpect(jsonPath("$.rutas[0].tiempoMin").value(15))
                .andExpect(jsonPath("$.rutas[0].exposicion").value(50))
                .andExpect(
                        jsonPath("$.rutas[0].pasos[0].instruccion").value("Sal por Calle Larios"));

        RecordedRequest peticion = OSRM.takeRequest();
        assertThat(peticion.getPath())
                .startsWith("/route/v1/foot/-4.421400,36.721300;-4.410000,36.719600?");
    }

    @Test
    @DisplayName("un origen fuera de Málaga se rechaza con 400 también sin sesión")
    void fueraDeMalagaSinSesion() throws Exception {
        mvc.perform(
                        post("/api/rutas")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
                                        {"origen": {"lat": 40.4168, "lon": -3.7038},
                                         "destino": {"lat": 36.7196, "lon": -4.4100}}
                                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("FUERA_DE_MALAGA"));
    }

    @Test
    @DisplayName("lee de application.yaml el timeout de 2 s, el peso 0,5 y el máximo de 3 s")
    void configuracion() {
        assertThat(properties.osrm().timeout()).hasSeconds(2);
        assertThat(properties.pesoEquilibrada()).isEqualTo(0.5);
        assertThat(properties.tiempoMaximoRespuesta()).hasSeconds(3);
    }
}

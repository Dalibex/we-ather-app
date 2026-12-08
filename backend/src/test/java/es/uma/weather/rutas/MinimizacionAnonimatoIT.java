package es.uma.weather.rutas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import es.uma.weather.TestcontainersConfiguration;
import es.uma.weather.usuarios.registro.JwtService;
import java.io.IOException;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * P2 Minimización y anonimato de las consultas (security-dsm.puml): pruebas TP-1 a TP-5 con la
 * aplicación entera (cadenas de seguridad, filtro JWT, logs y PostgreSQL en Testcontainers) y OSRM
 * simulado en la URL de la configuración.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
@DisplayName("P2 Minimización y anonimato de POST /api/rutas")
class MinimizacionAnonimatoIT {

    // Coordenadas con muchos decimales: si aparecen en un log o en una tabla, vienen de la
    // petición.
    private static final double LAT_ORIGEN = 36.721377;
    private static final double LON_ORIGEN = -4.421488;
    private static final double LAT_DESTINO = 36.719612;
    private static final double LON_DESTINO = -4.410034;
    private static final List<String> COORDENADAS =
            List.of("36.721377", "-4.421488", "36.719612", "-4.410034");

    private static final MockWebServer OSRM = new MockWebServer();
    private static final AtomicInteger PETICIONES_OSRM = new AtomicInteger();
    private static volatile boolean osrmCaido;
    private static final AtomicInteger SIGUIENTE_IP = new AtomicInteger(1);

    static {
        java.util.logging.Logger.getLogger(MockWebServer.class.getName())
                .setLevel(java.util.logging.Level.WARNING);
        OSRM.setDispatcher(
                new Dispatcher() {
                    @Override
                    public MockResponse dispatch(RecordedRequest peticion) {
                        PETICIONES_OSRM.incrementAndGet();
                        return osrmCaido
                                ? new MockResponse().setResponseCode(500)
                                : EntornoRutas.osrmResponde(RespuestasOsrm.tresAlternativas());
                    }
                });
        try {
            OSRM.start();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void osrmSimulado(DynamicPropertyRegistry registry) {
        registry.add("weather.rutas.osrm.url", () -> OSRM.url("/").toString());
        // MockWebServer escribe en el log cada petición que recibe, con su URL: es el doble de
        // prueba, no la aplicación, y se silencia para que no se confunda con ella en TP-4.
        registry.add("logging.level.okhttp3.mockwebserver", () -> "WARN");
    }

    @AfterAll
    static void apagarOsrm() throws IOException {
        OSRM.shutdown();
    }

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private RutasProperties propiedades;
    @MockitoSpyBean private JwtService jwtService;

    @BeforeEach
    void prepararMapaDeCalor() {
        osrmCaido = false;
        PETICIONES_OSRM.set(0);
        jdbc.update("DELETE FROM zone_heat");
        OffsetDateTime hora = OffsetDateTime.of(2026, 7, 20, 11, 0, 0, 0, ZoneOffset.UTC);
        jdbc.update(
                "INSERT INTO zone_heat VALUES ('Fresca', 36.70, -4.42, 10, ?, ?), "
                        + "('Calurosa', 36.74, -4.42, 90, ?, ?)",
                hora,
                hora,
                hora,
                hora);
    }

    @AfterEach
    void limpiar() {
        jdbc.update("DELETE FROM usuarios WHERE correo LIKE 'rutas-%@example.com'");
        jdbc.update("DELETE FROM zone_heat");
    }

    /** Cada prueba pide desde una IP distinta, para no tropezar con el límite de peticiones. */
    private static MockHttpServletRequestBuilder peticionValida(String ip) {
        return post("/api/rutas")
                .contentType(MediaType.APPLICATION_JSON)
                .content(EntornoRutas.cuerpo(LAT_ORIGEN, LON_ORIGEN, LAT_DESTINO, LON_DESTINO))
                .with(
                        peticion -> {
                            peticion.setRemoteAddr(ip);
                            return peticion;
                        });
    }

    private static String nuevaIp() {
        return "198.51.100." + SIGUIENTE_IP.getAndIncrement();
    }

    private ResultActions pedir(MockHttpServletRequestBuilder peticion) throws Exception {
        return mvc.perform(peticion);
    }

    @Test
    @DisplayName("TP-1: petición válida sin cabecera Authorization → 200")
    void TP1_peticionValidaSinAuthorization_devuelve200() throws Exception {
        pedir(peticionValida(nuevaIp()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rutas.length()").value(3));
        assertThat(PETICIONES_OSRM).hasValue(1);
    }

    @Test
    @DisplayName("TP-1: un token no válido no impide calcular rutas")
    void TP1_conUnTokenNoValido_devuelve200() throws Exception {
        pedir(peticionValida(nuevaIp()).header("Authorization", "Bearer no-es-un-token"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName(
            "TP-2: con el token de un usuario, misma respuesta que sin token y ninguna fila"
                    + " nueva ligada a él")
    void TP2_conTokenDeUnUsuario_mismaRespuestaYNingunaFilaLigadaAlUsuario() throws Exception {
        String respuestaRegistro =
                mvc.perform(
                                post("/api/v1/usuarios")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                """
                                                {"correo":"rutas-tp2@example.com",
                                                 "contrasena":"ContrasenaSegura123!",
                                                 "aceptaPrivacidad":true}"""))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        UUID idUsuario = UUID.fromString(JsonPath.read(respuestaRegistro, "$.id"));
        String token = jwtService.generateToken(idUsuario);
        Map<String, Long> filasAntes = filasPorTabla();

        String sinToken =
                pedir(peticionValida(nuevaIp()))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        String conToken =
                pedir(peticionValida(nuevaIp()).header("Authorization", "Bearer " + token))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();

        assertThat(conToken).isEqualTo(sinToken);
        assertThat(filasPorTabla()).isEqualTo(filasAntes);
        assertThat(tablasQueContienen(idUsuario.toString())).containsExactly("usuarios");
        // El token ni siquiera se lee: la consulta no se puede asociar a la cuenta.
        verify(jwtService, never()).extractIdUsuario(any());
    }

    @Test
    @DisplayName(
            "TP-3: ninguna tabla cambia ni contiene las coordenadas tras calcular una ruta"
                    + " (Testcontainers)")
    void TP3_calcularUnaRuta_noCambiaNingunaTablaNiGuardaLasCoordenadas() throws Exception {
        Map<String, Long> filasAntes = filasPorTabla();
        assertThat(filasAntes).isNotEmpty().containsKey("zone_heat");

        pedir(peticionValida(nuevaIp())).andExpect(status().isOk());

        assertThat(filasPorTabla()).isEqualTo(filasAntes);
        for (String coordenada : COORDENADAS) {
            assertThat(tablasQueContienen(coordenada)).as("tablas con " + coordenada).isEmpty();
        }
    }

    @Test
    @DisplayName(
            "TP-4: las coordenadas no aparecen en los logs con una petición válida, una inválida"
                    + " y OSRM caído")
    void TP4_lasCoordenadasNoAparecenEnLosLogs(CapturedOutput logs) throws Exception {
        // Válida
        pedir(peticionValida(nuevaIp())).andExpect(status().isOk());
        // Inválida: destino fuera de Málaga, con las mismas coordenadas de origen
        pedir(
                        post("/api/rutas")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        EntornoRutas.cuerpo(
                                                LAT_ORIGEN, LON_ORIGEN, 37.389123, -5.984456))
                                .with(
                                        peticion -> {
                                            peticion.setRemoteAddr(nuevaIp());
                                            return peticion;
                                        }))
                .andExpect(status().isBadRequest());
        // Inválida: JSON mal formado que lleva las coordenadas
        pedir(
                        post("/api/rutas")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"origen\":{\"lat\":36.721377,\"lon\":-4.421488},")
                                .with(
                                        peticion -> {
                                            peticion.setRemoteAddr(nuevaIp());
                                            return peticion;
                                        }))
                .andExpect(status().isBadRequest());
        // OSRM caído
        osrmCaido = true;
        pedir(peticionValida(nuevaIp())).andExpect(status().isServiceUnavailable());

        // Las coordenadas válidas sí llegaron a OSRM: la prueba tenía algo que filtrar.
        assertThat(PETICIONES_OSRM).hasValue(2);
        assertThat(logs.getAll()).contains("Cálculo de rutas no disponible");
        for (String coordenada : COORDENADAS) {
            assertThat(logs.getAll()).as("logs con " + coordenada).doesNotContain(coordenada);
        }
        assertThat(logs.getAll()).doesNotContain("37.389123").doesNotContain("-5.984456");
    }

    @Test
    @DisplayName("TP-5: el servidor simulado en la URL de OSRM configurada recibe la única llamada")
    void TP5_laUnicaLlamadaSalienteConLasCoordenadasVaAlOsrmConfigurado() throws Exception {
        assertThat(propiedades.osrm().url().toString()).isEqualTo(OSRM.url("/").toString());
        int antes = OSRM.getRequestCount();
        // Descarta las peticiones que hayan grabado otras pruebas.
        while (OSRM.takeRequest(10, java.util.concurrent.TimeUnit.MILLISECONDS) != null) {
            // nada
        }

        pedir(peticionValida(nuevaIp())).andExpect(status().isOk());

        assertThat(OSRM.getRequestCount() - antes).isEqualTo(1);
        RecordedRequest llamada = OSRM.takeRequest(1, java.util.concurrent.TimeUnit.SECONDS);
        assertThat(llamada).isNotNull();
        assertThat(llamada.getPath())
                .startsWith("/route/v1/foot/-4.421488,36.721377;-4.410034,36.719612");
    }

    @Test
    @DisplayName("RF-10: la respuesta llega en menos del tiempo máximo (3 s)")
    void RF10_respondeEnMenosDelTiempoMaximo() throws Exception {
        long inicio = System.nanoTime();
        pedir(peticionValida(nuevaIp())).andExpect(status().isOk());

        assertThat(Duration.ofNanos(System.nanoTime() - inicio))
                .isLessThan(propiedades.tiempoMaximoRespuesta());
    }

    @Test
    @DisplayName("PR-1: la clave del cliente es la IP de la conexión, no X-Forwarded-For")
    void PR1_laClaveDelClienteEsLaIpDeLaConexionNoXForwardedFor() throws Exception {
        String ip = nuevaIp();
        int maximo = propiedades.limitePeticiones().maxPeticiones();
        for (int i = 0; i < maximo; i++) {
            pedir(peticionValida(ip).header("X-Forwarded-For", "10.0.0." + i))
                    .andExpect(status().isOk());
        }

        pedir(peticionValida(ip).header("X-Forwarded-For", "10.0.1.1"))
                .andExpect(status().isTooManyRequests());
        assertThat(PETICIONES_OSRM).hasValue(maximo);
    }

    /** Filas de cada tabla del esquema public. */
    private Map<String, Long> filasPorTabla() {
        Map<String, Long> filas = new LinkedHashMap<>();
        for (String tabla : tablas()) {
            filas.put(tabla, jdbc.queryForObject("SELECT count(*) FROM " + tabla, Long.class));
        }
        return filas;
    }

    /** Tablas en las que alguna fila, leída como texto, contiene el valor. */
    private List<String> tablasQueContienen(String valor) {
        return tablas().stream()
                .filter(
                        tabla ->
                                jdbc.queryForObject(
                                                "SELECT count(*) FROM "
                                                        + tabla
                                                        + " t WHERE t::text LIKE ?",
                                                Long.class,
                                                "%" + valor + "%")
                                        > 0)
                .toList();
    }

    private List<String> tablas() {
        return jdbc.queryForList(
                "SELECT quote_ident(table_name) FROM information_schema.tables"
                        + " WHERE table_schema = 'public' AND table_type = 'BASE TABLE'"
                        + " ORDER BY table_name",
                String.class);
    }
}

package es.uma.weather.rutas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.SocketPolicy;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * P3 Limitación de peticiones (security-dsm.puml): pruebas TR-1 a TR-6, con los parámetros de
 * application.yaml (20 peticiones por cliente en una ventana fija de 60 s, timeout de OSRM de 2 s y
 * tiempo máximo de respuesta de 3 s) y un reloj simulado.
 */
@DisplayName("P3 Limitación de peticiones de POST /api/rutas")
class LimitacionPeticionesTest {

    private static final String CLIENTE_A = "203.0.113.10";
    private static final String CLIENTE_B = "203.0.113.20";

    private final EntornoRutas entorno = new EntornoRutas();
    private final int maximo = entorno.propiedades.limitePeticiones().maxPeticiones();
    private final Duration ventana = entorno.propiedades.limitePeticiones().ventana();

    // Todo lo que se registra mientras dura la prueba, de cualquier logger.
    private final ListAppender<ILoggingEvent> logs = new ListAppender<>();
    private final Logger raiz = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);

    LimitacionPeticionesTest() throws IOException {}

    @BeforeEach
    void capturarLogs() {
        logs.start();
        raiz.addAppender(logs);
    }

    @AfterEach
    void cerrar() throws IOException {
        raiz.detachAppender(logs);
        entorno.close();
    }

    private ResultActions pedirDesde(String ip) throws Exception {
        return entorno.mvc.perform(
                post("/api/rutas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(EntornoRutas.cuerpoValido())
                        .with(
                                peticion -> {
                                    peticion.setRemoteAddr(ip);
                                    return peticion;
                                }));
    }

    /** TR-1: las peticiones permitidas en la ventana. */
    private void agotarElLimite(String ip) throws Exception {
        entorno.conTresAlternativas(maximo);
        for (int i = 0; i < maximo; i++) {
            pedirDesde(ip).andExpect(status().isOk());
        }
    }

    @Test
    @DisplayName("los parámetros son los del DSM: 20 peticiones por ventana de 60 s")
    void losParametrosSonLosDelDsm() {
        assertThat(maximo).isEqualTo(20);
        assertThat(ventana).isEqualTo(Duration.ofSeconds(60));
    }

    @Test
    @DisplayName("TR-1: las máximas peticiones de un cliente en la ventana → todas 200")
    void TR1_maximasPeticionesDeUnClienteEnLaVentana_todas200() throws Exception {
        agotarElLimite(CLIENTE_A);

        assertThat(entorno.osrm.getRequestCount()).isEqualTo(maximo);
    }

    @Test
    @DisplayName("TR-2: una petición más en la misma ventana → 429 con Retry-After y sin OSRM")
    void TR2_unaPeticionMasEnLaMismaVentana_devuelve429ConRetryAfterYOsrmNoLaRecibe()
            throws Exception {
        agotarElLimite(CLIENTE_A);
        entorno.reloj.avanzar(Duration.ofSeconds(15));
        entorno.osrm.enqueue(EntornoRutas.osrmResponde(RespuestasOsrm.tresAlternativas()));

        pedirDesde(CLIENTE_A)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "45"))
                .andExpect(jsonPath("$.codigo").value("DEMASIADAS_PETICIONES"));

        assertThat(entorno.osrm.getRequestCount()).as("llamadas a OSRM").isEqualTo(maximo);
        assertThat(entorno.lecturasMapa).as("lecturas del mapa de calor").hasValue(maximo);
    }

    @Test
    @DisplayName("TR-2: el cliente sigue bloqueado aunque insista durante la ventana")
    void TR2_insistirNoAlargaNiLevantaElBloqueo() throws Exception {
        agotarElLimite(CLIENTE_A);
        for (int i = 0; i < 5; i++) {
            pedirDesde(CLIENTE_A).andExpect(status().isTooManyRequests());
        }
        entorno.reloj.avanzar(ventana.minusSeconds(1));
        pedirDesde(CLIENTE_A)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "1"));
        assertThat(entorno.osrm.getRequestCount()).isEqualTo(maximo);
    }

    @Test
    @DisplayName("TR-3: tras TR-2, pasa la ventana (reloj simulado) → 200")
    void TR3_trasElRechazoPasaLaVentana_vuelveASerAtendido() throws Exception {
        agotarElLimite(CLIENTE_A);
        pedirDesde(CLIENTE_A).andExpect(status().isTooManyRequests());

        entorno.reloj.avanzar(ventana);
        entorno.conTresAlternativas(1);

        pedirDesde(CLIENTE_A).andExpect(status().isOk());
        assertThat(entorno.osrm.getRequestCount()).isEqualTo(maximo + 1);
    }

    @Test
    @DisplayName("TR-4: con el cliente A bloqueado, pide el cliente B → 200")
    void TR4_conElClienteABloqueado_elClienteBEsAtendido() throws Exception {
        agotarElLimite(CLIENTE_A);
        pedirDesde(CLIENTE_A).andExpect(status().isTooManyRequests());
        entorno.conTresAlternativas(1);

        pedirDesde(CLIENTE_B).andExpect(status().isOk());
        assertThat(entorno.osrm.getRequestCount()).isEqualTo(maximo + 1);
    }

    @Test
    @DisplayName("TR-5: OSRM tarda más que su timeout → 503 dentro del tiempo máximo")
    void TR5_osrmTardaMasQueSuTimeout_devuelve503DentroDelTiempoMaximo() throws Exception {
        assertThat(entorno.propiedades.osrm().timeout()).isEqualTo(Duration.ofSeconds(2));
        assertThat(entorno.propiedades.tiempoMaximoRespuesta()).isEqualTo(Duration.ofSeconds(3));
        long esperaOsrmMs = entorno.propiedades.osrm().timeout().toMillis() + 2000;
        entorno.osrm.enqueue(
                EntornoRutas.osrmResponde(RespuestasOsrm.tresAlternativas())
                        .setHeadersDelay(esperaOsrmMs, TimeUnit.MILLISECONDS));

        assertRespondeNoDisponibleATiempo();
    }

    @Test
    @DisplayName("TR-5: OSRM manda las cabeceras pero el cuerpo tarda más que su timeout → 503")
    void TR5_cuerpoDeOsrmTardaMasQueSuTimeout_devuelve503DentroDelTiempoMaximo() throws Exception {
        long esperaOsrmMs = entorno.propiedades.osrm().timeout().toMillis() + 2000;
        entorno.osrm.enqueue(
                EntornoRutas.osrmResponde(RespuestasOsrm.tresAlternativas())
                        .setBodyDelay(esperaOsrmMs, TimeUnit.MILLISECONDS));

        assertRespondeNoDisponibleATiempo();
    }

    @Test
    @DisplayName("TR-5: OSRM responde 500 → 503 dentro del tiempo máximo")
    void TR5_osrmResponde500_devuelve503DentroDelTiempoMaximo() throws Exception {
        entorno.osrm.enqueue(new MockResponse().setResponseCode(500).setBody("error"));

        assertRespondeNoDisponibleATiempo();
    }

    @Test
    @DisplayName("TR-5: OSRM corta la conexión → 503 dentro del tiempo máximo")
    void TR5_osrmCortaLaConexion_devuelve503DentroDelTiempoMaximo() throws Exception {
        entorno.osrm.enqueue(new MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START));

        assertRespondeNoDisponibleATiempo();
    }

    @Test
    @DisplayName("TR-5: OSRM apagado → 503 dentro del tiempo máximo")
    void TR5_osrmApagado_devuelve503DentroDelTiempoMaximo() throws Exception {
        entorno.osrm.shutdown();

        assertRespondeNoDisponibleATiempo();
    }

    private void assertRespondeNoDisponibleATiempo() throws Exception {
        long inicio = System.nanoTime();
        String respuesta =
                pedirDesde(CLIENTE_A)
                        .andExpect(status().isServiceUnavailable())
                        .andExpect(jsonPath("$.codigo").value("RUTAS_NO_DISPONIBLES"))
                        .andExpect(
                                jsonPath("$.mensaje")
                                        .value(RutasControllerAdvice.MENSAJE_NO_DISPONIBLE))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        Duration transcurrido = Duration.ofNanos(System.nanoTime() - inicio);

        assertThat(transcurrido).isLessThan(entorno.propiedades.tiempoMaximoRespuesta());
        // El mensaje claro no expone la URL de OSRM (PV-4).
        assertThat(respuesta).doesNotContain("/route/v1").doesNotContain("Exception");
    }

    @Test
    @DisplayName("TR-6: tras TR-2 hay una entrada del rechazo en el registro, sin coordenadas")
    void TR6_trasElRechazo_elRegistroTieneUnaEntradaSinCoordenadas() throws Exception {
        agotarElLimite(CLIENTE_A);
        pedirDesde(CLIENTE_A).andExpect(status().isTooManyRequests());

        List<ILoggingEvent> rechazos =
                logs.list.stream()
                        .filter(evento -> RegistroAccesos.NOMBRE.equals(evento.getLoggerName()))
                        .toList();
        assertThat(rechazos).hasSize(1);
        String entrada = rechazos.getFirst().getFormattedMessage();
        assertThat(entrada)
                .contains("fecha=" + entorno.reloj.instant())
                .contains("accion=" + RegistroAccesos.ACCION_RECHAZO_POR_LIMITE)
                .contains("ip=" + CLIENTE_A);
        // Ni la entrada del rechazo ni ninguna otra línea registrada llevan las coordenadas.
        for (ILoggingEvent evento : logs.list) {
            assertThat(evento.getFormattedMessage())
                    .doesNotContain("36.7213")
                    .doesNotContain("-4.4214")
                    .doesNotContain("36.7196")
                    .doesNotContain("-4.41");
        }
    }
}

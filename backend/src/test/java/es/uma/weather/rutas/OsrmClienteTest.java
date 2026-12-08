package es.uma.weather.rutas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** RF-4: cliente de OSRM. */
@DisplayName("OsrmCliente")
class OsrmClienteTest {

    private static final Coordenada ORIGEN = new Coordenada(36.7213, -4.4214);
    private static final Coordenada DESTINO = new Coordenada(36.7196, -4.41);

    private final MockWebServer osrm = new MockWebServer();
    private final OsrmCliente cliente;

    OsrmClienteTest() throws IOException {
        osrm.start();
        cliente =
                new OsrmCliente(
                        new RutasProperties.Osrm(osrm.url("/").uri(), Duration.ofSeconds(2)),
                        JsonMapper.builder().build());
    }

    @AfterEach
    void cerrar() throws IOException {
        cliente.close();
        osrm.shutdown();
    }

    @Test
    void leeDistanciaDuracionGeometriaYManiobrasDeCadaAlternativa() {
        osrm.enqueue(EntornoRutas.osrmResponde(RespuestasOsrm.tresAlternativas()));

        List<AlternativaOsrm> alternativas = cliente.alternativas(ORIGEN, DESTINO);

        assertThat(alternativas).hasSize(3);
        AlternativaOsrm primera = alternativas.getFirst();
        assertThat(primera.distanciaM()).isEqualTo(1500);
        assertThat(primera.duracionS()).isEqualTo(1200);
        assertThat(primera.geometria())
                .containsExactly(
                        new Coordenada(36.70, RespuestasOsrm.LON),
                        new Coordenada(36.71, RespuestasOsrm.LON));
        assertThat(primera.maniobras())
                .extracting(AlternativaOsrm.ManiobraOsrm::tipo)
                .containsExactly("depart", "roundabout", "arrive");
        assertThat(primera.maniobras().get(1).salida()).isEqualTo(2);
        assertThat(primera.maniobras().get(1).calle()).isEqualTo("Avenida de Andalucía");
    }

    @Test
    void laUrlBaseConBarraFinalNoDuplicaLaBarra() throws Exception {
        osrm.enqueue(EntornoRutas.osrmResponde(RespuestasOsrm.tresAlternativas()));

        cliente.alternativas(ORIGEN, DESTINO);

        assertThat(osrm.takeRequest().getPath()).startsWith("/route/v1/foot/");
    }

    @Test
    void unaRespuestaConOtroFormatoEsUnErrorControlado() {
        osrm.enqueue(EntornoRutas.osrmResponde("{\"code\":\"Ok\",\"routes\":[{\"distance\":1}]}"));

        assertThatThrownBy(() -> cliente.alternativas(ORIGEN, DESTINO))
                .isInstanceOf(OsrmNoDisponibleException.class);
    }

    @Test
    void unaRespuestaQueNoEsJsonEsUnErrorControlado() {
        osrm.enqueue(EntornoRutas.osrmResponde("<html>"));

        assertThatThrownBy(() -> cliente.alternativas(ORIGEN, DESTINO))
                .isInstanceOf(OsrmNoDisponibleException.class);
    }

    @Test
    void sinRutasEsUnErrorControlado() {
        osrm.enqueue(EntornoRutas.osrmResponde("{\"code\":\"Ok\",\"routes\":[]}"));

        assertThatThrownBy(() -> cliente.alternativas(ORIGEN, DESTINO))
                .isInstanceOf(OsrmNoDisponibleException.class);
    }

    @Test
    void noSigueRedirecciones() {
        // PP-5: una redirección podría llevar las coordenadas a otro servidor.
        osrm.enqueue(
                new MockResponse()
                        .setResponseCode(302)
                        .setHeader("Location", "http://otro-servidor.invalid/route"));

        assertThatThrownBy(() -> cliente.alternativas(ORIGEN, DESTINO))
                .isInstanceOf(OsrmNoDisponibleException.class)
                .hasMessage("OSRM respondió con el estado 302");
        assertThat(osrm.getRequestCount()).isEqualTo(1);
    }

    @Test
    void elErrorNoLlevaLaUrlNiLasCoordenadasNiUnaCausa() {
        osrm.enqueue(new MockResponse().setResponseCode(500));

        assertThatThrownBy(() -> cliente.alternativas(ORIGEN, DESTINO))
                .isInstanceOf(OsrmNoDisponibleException.class)
                .hasNoCause()
                .message()
                .doesNotContain("36.7213")
                .doesNotContain("-4.4214")
                .doesNotContain(osrm.getHostName() + ":" + osrm.getPort());
    }
}

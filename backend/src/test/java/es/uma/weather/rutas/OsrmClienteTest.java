package es.uma.weather.rutas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

@DisplayName("OsrmCliente: pide a OSRM las alternativas a pie")
class OsrmClienteTest {

    private MockWebServer osrm;

    @BeforeEach
    void arrancar() throws IOException {
        osrm = new MockWebServer();
        osrm.start();
    }

    @AfterEach
    void parar() throws IOException {
        osrm.shutdown();
    }

    private OsrmCliente cliente(Duration timeout) {
        return new OsrmCliente(
                RestClient.builder(),
                JsonMapper.builder().build(),
                Osrm.properties(osrm.url("/").toString(), timeout));
    }

    private OsrmCliente cliente() {
        return cliente(Duration.ofSeconds(2));
    }

    private void responder(int estado, String cuerpo) {
        osrm.enqueue(
                new MockResponse()
                        .setResponseCode(estado)
                        .setHeader("Content-Type", "application/json")
                        .setBody(cuerpo));
    }

    @Test
    @DisplayName("llama a /route/v1/foot/{lon,lat;lon,lat} con alternatives=3, steps y geojson")
    void pideLaRutaAPieConLosParametrosDelContrato() throws InterruptedException {
        responder(
                200,
                Osrm.respuesta(
                        Osrm.ruta(
                                100,
                                72,
                                new double[][] {{36.7213, -4.4214}, {36.7196, -4.4100}},
                                Osrm.paso("arrive", null, "", 0))));

        cliente().alternativas(Osrm.ORIGEN, Osrm.DESTINO);

        RecordedRequest peticion = osrm.takeRequest();
        assertThat(peticion.getMethod()).isEqualTo("GET");
        assertThat(peticion.getRequestUrl().encodedPath())
                .isEqualTo("/route/v1/foot/-4.421400,36.721300;-4.410000,36.719600");
        assertThat(peticion.getRequestUrl().queryParameter("alternatives")).isEqualTo("3");
        assertThat(peticion.getRequestUrl().queryParameter("steps")).isEqualTo("true");
        assertThat(peticion.getRequestUrl().queryParameter("geometries")).isEqualTo("geojson");
    }

    @Test
    @DisplayName("devuelve cada alternativa con su distancia, duración, geometría y maniobras")
    void leeLasAlternativas() {
        responder(
                200,
                Osrm.respuesta(
                        Osrm.ruta(
                                1250.4,
                                900,
                                new double[][] {
                                    {36.7213, -4.4214}, {36.7205, -4.4150}, {36.7196, -4.4100}
                                },
                                Osrm.paso("depart", null, "Calle Larios", 120),
                                Osrm.paso("turn", "left", "Alameda Principal", 1130.4),
                                Osrm.paso("arrive", null, "", 0)),
                        Osrm.ruta(
                                1400,
                                1000,
                                new double[][] {{36.7213, -4.4214}, {36.7196, -4.4100}},
                                Osrm.paso("arrive", null, "", 0))));

        List<AlternativaOsrm> alternativas = cliente().alternativas(Osrm.ORIGEN, Osrm.DESTINO);

        assertThat(alternativas).hasSize(2);
        AlternativaOsrm primera = alternativas.get(0);
        assertThat(primera.distanciaM()).isEqualTo(1250.4);
        assertThat(primera.duracionS()).isEqualTo(900);
        assertThat(primera.geometria())
                .containsExactly(
                        new Coordenada(36.7213, -4.4214),
                        new Coordenada(36.7205, -4.4150),
                        new Coordenada(36.7196, -4.4100));
        assertThat(primera.maniobras())
                .containsExactly(
                        new ManiobraOsrm("depart", null, null, "Calle Larios", 120),
                        new ManiobraOsrm("turn", "left", null, "Alameda Principal", 1130.4),
                        new ManiobraOsrm("arrive", null, null, "", 0));
    }

    @Test
    @DisplayName("lee la salida de una rotonda")
    void leeLaSalidaDeUnaRotonda() {
        String paso =
                "{\"distance\":50,\"name\":\"Avenida de Andalucía\",\"maneuver\":"
                        + "{\"type\":\"roundabout\",\"modifier\":\"right\",\"exit\":2}}";
        responder(
                200,
                Osrm.respuesta(
                        Osrm.ruta(
                                50,
                                40,
                                new double[][] {{36.7213, -4.4214}, {36.72, -4.42}},
                                paso)));

        AlternativaOsrm alternativa = cliente().alternativas(Osrm.ORIGEN, Osrm.DESTINO).get(0);

        assertThat(alternativa.maniobras())
                .containsExactly(
                        new ManiobraOsrm("roundabout", "right", 2, "Avenida de Andalucía", 50));
    }

    @Test
    @DisplayName("si OSRM no encuentra ruta, lo dice con RutaNoEncontradaException")
    void sinRuta() {
        responder(400, "{\"code\":\"NoRoute\",\"message\":\"Impossible route\"}");

        assertThatThrownBy(() -> cliente().alternativas(Osrm.ORIGEN, Osrm.DESTINO))
                .isInstanceOf(RutaNoEncontradaException.class);
    }

    @Test
    @DisplayName("una respuesta Ok sin rutas también es que no hay ruta")
    void okSinRutas() {
        responder(200, Osrm.respuesta());

        assertThatThrownBy(() -> cliente().alternativas(Osrm.ORIGEN, Osrm.DESTINO))
                .isInstanceOf(RutaNoEncontradaException.class);
    }

    @Test
    @DisplayName("un error 500 de OSRM es un error controlado")
    void errorDelServidor() {
        responder(500, "Internal Server Error");

        assertThatThrownBy(() -> cliente().alternativas(Osrm.ORIGEN, Osrm.DESTINO))
                .isInstanceOf(OsrmNoDisponibleException.class);
    }

    @Test
    @DisplayName("una petición que OSRM rechaza es un error controlado")
    void peticionRechazada() {
        responder(400, "{\"code\":\"InvalidQuery\"}");

        assertThatThrownBy(() -> cliente().alternativas(Osrm.ORIGEN, Osrm.DESTINO))
                .isInstanceOf(OsrmNoDisponibleException.class)
                .hasMessageContaining("InvalidQuery");
    }

    @Test
    @DisplayName("una respuesta que no es JSON es un error controlado")
    void respuestaQueNoEsJson() {
        responder(200, "<html>proxy</html>");

        assertThatThrownBy(() -> cliente().alternativas(Osrm.ORIGEN, Osrm.DESTINO))
                .isInstanceOf(OsrmNoDisponibleException.class);
    }

    @Test
    @DisplayName("una ruta sin geometría es un error controlado")
    void rutaSinGeometria() {
        responder(200, Osrm.respuesta("{\"distance\":10,\"duration\":8,\"legs\":[]}"));

        assertThatThrownBy(() -> cliente().alternativas(Osrm.ORIGEN, Osrm.DESTINO))
                .isInstanceOf(OsrmNoDisponibleException.class);
    }

    @Test
    @DisplayName("si OSRM no está levantado, lanza un error controlado sin las coordenadas")
    void osrmCaido() throws IOException {
        OsrmCliente cliente = cliente();
        osrm.shutdown();

        assertThatThrownBy(() -> cliente.alternativas(Osrm.ORIGEN, Osrm.DESTINO))
                .isInstanceOf(OsrmNoDisponibleException.class)
                .hasNoCause()
                .message()
                .doesNotContain("36.72", "-4.42", "4.41");
    }

    @Test
    @DisplayName("si OSRM tarda más que el timeout, deja de esperar y lanza un error controlado")
    void osrmLento() {
        osrm.enqueue(new MockResponse().setBody("{}").setHeadersDelay(5, TimeUnit.SECONDS));
        OsrmCliente cliente = cliente(Duration.ofMillis(300));

        long inicio = System.nanoTime();
        assertThatThrownBy(() -> cliente.alternativas(Osrm.ORIGEN, Osrm.DESTINO))
                .isInstanceOf(OsrmNoDisponibleException.class);
        assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(Duration.ofSeconds(2));
    }
}

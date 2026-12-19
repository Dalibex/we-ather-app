package es.uma.weather.ia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

class HeatAdviceServiceTest {

    private static final String API_URL = "https://deepseek.test";
    private static final String API_KEY = "test-key-not-a-real-secret";

    private RestClient.Builder builder;
    private MockRestServiceServer server;
    private HeatAdviceService service;

    @BeforeEach
    void setUp() {
        builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        service = new HeatAdviceService(builder, API_URL, API_KEY, "deepseek-chat");
    }

    @Test
    void enviaContextoYDevuelveElConsejoDelModelo() {
        server.expect(requestTo(API_URL + "/chat/completions"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer " + API_KEY))
                .andExpect(
                        content().string(org.hamcrest.Matchers.containsString("Centro de Málaga")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("heatScore")))
                .andRespond(
                        withSuccess(
                                """
                                {"choices":[{"message":{"content":"Evita el sol y bebe agua."}}]}
                                """,
                                MediaType.APPLICATION_JSON));

        HeatAdviceResponse response = service.advise(request());

        assertEquals("Centro de Málaga", response.zoneName());
        assertEquals("Evita el sol y bebe agua.", response.advice());
        assertEquals("deepseek-chat", response.model());
        server.verify();
    }

    @Test
    void desactivaElRazonamientoParaQueLosTokensSeUsenEnLaRespuesta() {
        server.expect(requestTo(API_URL + "/chat/completions"))
                .andExpect(
                        content()
                                .json(
                                        """
                                        {"thinking":{"type":"disabled"}}
                                        """))
                .andRespond(
                        withSuccess(
                                """
                                {"choices":[{"message":{"content":"Busca sombra."}}]}
                                """,
                                MediaType.APPLICATION_JSON));

        service.advise(request());

        server.verify();
    }

    @Test
    void noConfiguradaLaClaveResponde503SinLlamarAlProveedor() {
        HeatAdviceService sinClave =
                new HeatAdviceService(RestClient.builder(), API_URL, " ", "deepseek-chat");

        ResponseStatusException exception =
                assertThrows(ResponseStatusException.class, () -> sinClave.advise(request()));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exception.getStatusCode());
        server.verify();
    }

    @Test
    void respuestaDelProveedorSinChoicesResponde502() {
        server.expect(requestTo(API_URL + "/chat/completions"))
                .andRespond(withSuccess("{\"choices\":[]}", MediaType.APPLICATION_JSON));

        ResponseStatusException exception =
                assertThrows(ResponseStatusException.class, () -> service.advise(request()));

        assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatusCode());
        server.verify();
    }

    @Test
    void contenidoVacioPorLimiteDeTokensResponde502IndicandoElMotivo() {
        server.expect(requestTo(API_URL + "/chat/completions"))
                .andRespond(
                        withSuccess(
                                """
                                {"choices":[{"message":{"content":""},"finish_reason":"length"}]}
                                """,
                                MediaType.APPLICATION_JSON));

        ResponseStatusException exception =
                assertThrows(ResponseStatusException.class, () -> service.advise(request()));

        assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatusCode());
        assertTrue(exception.getReason().contains("finish_reason: length"), exception.getReason());
        server.verify();
    }

    @Test
    void errorHttpDelProveedorSeTraduceA502() {
        server.expect(requestTo(API_URL + "/chat/completions")).andRespond(withServerError());

        ResponseStatusException exception =
                assertThrows(ResponseStatusException.class, () -> service.advise(request()));

        assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatusCode());
        server.verify();
    }

    private static HeatAdviceRequest request() {
        return new HeatAdviceRequest(
                "Centro de Málaga",
                36.7213,
                -4.4214,
                36.0,
                55.0,
                8.0,
                850.0,
                8.0,
                82.0,
                "¿Qué precauciones debería tomar?");
    }
}

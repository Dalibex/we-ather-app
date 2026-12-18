package es.uma.weather.shared.security;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import es.uma.weather.adviceAI.HeatAdviceController;
import es.uma.weather.adviceAI.HeatAdviceRequest;
import es.uma.weather.adviceAI.HeatAdviceResponse;
import es.uma.weather.adviceAI.HeatAdviceService;
import es.uma.weather.usuarios.UsuarioService;
import es.uma.weather.usuarios.registro.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** El endpoint del asistente solo se puede utilizar con una sesión autenticada. */
@WebMvcTest(HeatAdviceController.class)
@Import(SecurityConfig.class)
class HeatAdviceSecurityTest {

    @Autowired private MockMvc mvc;

    @MockitoBean private HeatAdviceService service;
    @MockitoBean private JwtService jwtService;
    @MockitoBean private UsuarioService usuarioService;

    @Test
    void rechazaPeticionesSinAutenticar() throws Exception {
        mvc.perform(
                        post("/api/ai/heat-advice")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(validRequest()))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(service);
    }

    @Test
    @WithMockUser
    void permiteLaPeticionAutenticada() throws Exception {
        when(service.advise(org.mockito.ArgumentMatchers.any()))
                .thenReturn(new HeatAdviceResponse("Centro", "Busca sombra.", "deepseek-flash"));

        mvc.perform(
                        post("/api/ai/heat-advice")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(validRequest()))
                .andExpect(status().isOk());

        verify(service).advise(org.mockito.ArgumentMatchers.any(HeatAdviceRequest.class));
    }

    private static String validRequest() {
        return """
                {
                  "zoneName": "Centro",
                  "latitude": 36.7213,
                  "longitude": -4.4214,
                  "temperatureC": 36.0,
                  "relativeHumidityPct": 55.0,
                  "windSpeedKmh": 8.0,
                  "radiationWm2": 850.0,
                  "uvIndex": 8.0,
                  "heatScore": 82.0,
                  "question": "¿Qué precauciones debería tomar?"
                }
                """;
    }
}

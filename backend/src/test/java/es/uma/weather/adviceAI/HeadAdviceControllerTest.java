package es.uma.weather.adviceAI;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import es.uma.weather.usuarios.UsuarioService;
import es.uma.weather.usuarios.registro.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Contrato HTTP y validación de la entrada del asistente de prevención del calor. */
@WebMvcTest(HeatAdviceController.class)
@AutoConfigureMockMvc(addFilters = false)
class HeatAdviceControllerTest {

    @Autowired private MockMvc mvc;

    @MockitoBean private HeatAdviceService service;
    // Dependencias del filtro JWT que la slice MVC puede descubrir aunque aquí no se use.
    @MockitoBean private JwtService jwtService;
    @MockitoBean private UsuarioService usuarioService;

    @Test
    void devuelveElConsejoGenerado() throws Exception {
        when(service.advise(org.mockito.ArgumentMatchers.any()))
                .thenReturn(
                        new HeatAdviceResponse(
                                "Centro de Málaga", "Busca sombra y bebe agua.", "deepseek-flash"));

        mvc.perform(
                        post("/api/ai/heat-advice")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(validRequest()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.zoneName").value("Centro de Málaga"))
                .andExpect(jsonPath("$.advice").value("Busca sombra y bebe agua."))
                .andExpect(jsonPath("$.model").value("deepseek-flash"));

        verify(service).advise(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rechazaTemperaturaFueraDeRangoSinInvocarElServicio() throws Exception {
        String invalidRequest = validRequest().replace("36.0", "150.0");

        mvc.perform(
                        post("/api/ai/heat-advice")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(invalidRequest))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    private static String validRequest() {
        return """
                {
                  "zoneName": "Centro de Málaga",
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

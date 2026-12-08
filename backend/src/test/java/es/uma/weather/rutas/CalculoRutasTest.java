package es.uma.weather.rutas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** Requisitos funcionales de {@code POST /api/rutas} (RF-1, RF-4 a RF-8), con OSRM simulado. */
@DisplayName("Cálculo de rutas: POST /api/rutas")
class CalculoRutasTest {

    private final EntornoRutas entorno = new EntornoRutas();

    CalculoRutasTest() throws IOException {}

    @AfterEach
    void cerrar() throws IOException {
        entorno.close();
    }

    private ResultActions pedir() throws Exception {
        return entorno.mvc.perform(
                post("/api/rutas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(EntornoRutas.cuerpoValido()));
    }

    @Test
    @DisplayName("RF-4: pide a OSRM las alternativas a pie con steps y geometría GeoJSON")
    void RF4_consultaOsrmConLosParametrosDelContrato() throws Exception {
        entorno.conTresAlternativas(1);

        pedir().andExpect(status().isOk());

        RecordedRequest consulta = entorno.osrm.takeRequest();
        assertThat(consulta.getMethod()).isEqualTo("GET");
        assertThat(consulta.getRequestUrl().encodedPath())
                .isEqualTo("/route/v1/foot/-4.4214,36.7213;-4.41,36.7196");
        assertThat(consulta.getRequestUrl().queryParameter("alternatives")).isEqualTo("3");
        assertThat(consulta.getRequestUrl().queryParameter("steps")).isEqualTo("true");
        assertThat(consulta.getRequestUrl().queryParameter("geometries")).isEqualTo("geojson");
    }

    @Test
    @DisplayName("RF-1, RF-5, RF-6, RF-7: tres rutas con su resumen y su exposición")
    void RF6_eligeLaCortaLaFrescaYLaEquilibrada() throws Exception {
        entorno.conTresAlternativas(1);

        pedir().andExpect(status().isOk())
                // CORTA: la de 1000 m, por la zona calurosa.
                .andExpect(jsonPath("$.rutas[0].tipo").value("CORTA"))
                .andExpect(jsonPath("$.rutas[0].distanciaM").value(1000))
                .andExpect(jsonPath("$.rutas[0].tiempoMin").value(13)) // 750 s = 12,5 min
                .andExpect(jsonPath("$.rutas[0].exposicion").value(90))
                // FRESCA: la de 1500 m, por la zona fresca.
                .andExpect(jsonPath("$.rutas[1].tipo").value("FRESCA"))
                .andExpect(jsonPath("$.rutas[1].distanciaM").value(1500))
                .andExpect(jsonPath("$.rutas[1].tiempoMin").value(20))
                .andExpect(jsonPath("$.rutas[1].exposicion").value(10))
                // EQUILIBRADA: la de 1100 m, mitad y mitad.
                .andExpect(jsonPath("$.rutas[2].tipo").value("EQUILIBRADA"))
                .andExpect(jsonPath("$.rutas[2].distanciaM").value(1100))
                .andExpect(jsonPath("$.rutas[2].tiempoMin").value(15))
                .andExpect(jsonPath("$.rutas[2].exposicion").value(50));
    }

    @Test
    @DisplayName("RF-8: los pasos se traducen al español en el orden de OSRM")
    void RF8_pasosEnEspanolYEnOrden() throws Exception {
        entorno.conTresAlternativas(1);

        pedir().andExpect(status().isOk())
                .andExpect(jsonPath("$.rutas[0].pasos.length()").value(4))
                .andExpect(
                        jsonPath("$.rutas[0].pasos[0].instruccion")
                                .value("Empieza a caminar por Calle Larios"))
                .andExpect(jsonPath("$.rutas[0].pasos[0].calle").value("Calle Larios"))
                .andExpect(jsonPath("$.rutas[0].pasos[0].distanciaM").value(120))
                .andExpect(
                        jsonPath("$.rutas[0].pasos[1].instruccion")
                                .value("Gira a la izquierda por Calle Granada"))
                .andExpect(jsonPath("$.rutas[0].pasos[1].distanciaM").value(300))
                .andExpect(
                        jsonPath("$.rutas[0].pasos[2].instruccion")
                                .value("Continúa por la vía sin nombre"))
                .andExpect(jsonPath("$.rutas[0].pasos[2].calle").value(""))
                .andExpect(
                        jsonPath("$.rutas[0].pasos[3].instruccion")
                                .value("Has llegado a tu destino"))
                .andExpect(
                        jsonPath("$.rutas[1].pasos[1].instruccion")
                                .value(
                                        "En la rotonda, toma la 2.ª salida por Avenida de Andalucía"));
    }

    @Test
    @DisplayName("RF-6: con una sola alternativa, es a la vez corta, fresca y equilibrada")
    void RF6_unaSolaAlternativa_seRepiteEnLosTresTipos() throws Exception {
        entorno.osrm.enqueue(
                EntornoRutas.osrmResponde(RespuestasOsrm.conRutas(RespuestasOsrm.MEDIA_TEMPLADA)));

        pedir().andExpect(status().isOk())
                .andExpect(jsonPath("$.rutas.length()").value(3))
                .andExpect(
                        jsonPath("$.rutas[*].tipo")
                                .value(
                                        org.hamcrest.Matchers.contains(
                                                "CORTA", "FRESCA", "EQUILIBRADA")))
                .andExpect(
                        jsonPath("$.rutas[*].distanciaM")
                                .value(org.hamcrest.Matchers.contains(1100, 1100, 1100)));
    }

    @Test
    @DisplayName("RF-6: con dos alternativas, se repite la que corresponda")
    void RF6_dosAlternativas_seRepiteLaQueCorresponda() throws Exception {
        entorno.osrm.enqueue(
                EntornoRutas.osrmResponde(
                        RespuestasOsrm.conRutas(
                                RespuestasOsrm.LARGA_FRESCA, RespuestasOsrm.CORTA_CALUROSA)));

        // Corta 1000/90 y fresca 1500/10: las dos cuestan 0,5 y el empate lo gana la corta.
        pedir().andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.rutas[*].distanciaM")
                                .value(org.hamcrest.Matchers.contains(1000, 1500, 1000)));
    }

    @Test
    @DisplayName("RF-5: usa el último mapa de calor; si todavía no hay ninguno, 503 claro")
    void RF5_sinMapaDeCalor_devuelve503SinLlamarAOsrm() throws Exception {
        entorno.sinMapaDeCalor();
        entorno.conTresAlternativas(1);

        pedir().andExpect(status().isServiceUnavailable())
                .andExpect(
                        jsonPath("$.mensaje").value(RutasControllerAdvice.MENSAJE_NO_DISPONIBLE));
        assertThat(entorno.lecturasMapa).hasValue(1);
        assertThat(entorno.osrm.getRequestCount()).isZero();
    }

    @Test
    @DisplayName("RF-4: si OSRM no encuentra ruta, error controlado (503)")
    void RF4_osrmSinRuta_devuelve503() throws Exception {
        entorno.osrm.enqueue(
                EntornoRutas.osrmResponde(
                        "{\"code\":\"NoRoute\",\"message\":\"Impossible route\"}"));

        pedir().andExpect(status().isServiceUnavailable());
    }
}

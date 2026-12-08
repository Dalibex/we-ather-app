package es.uma.weather.rutas;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code POST /api/rutas}: las tres rutas a pie entre un origen y un destino de Málaga.
 *
 * <p>Es público y no recibe el usuario autenticado aunque la petición traiga un token (PP-1, PP-2).
 * Por orden: límite de peticiones del cliente (P3), validación de la entrada (P1) y cálculo.
 */
@RestController
class RutasController {

    private final LimitadorPorCliente limitador;
    private final RegistroAccesos registroAccesos;
    private final ValidadorPeticionRuta validador;
    private final RutasService servicio;

    RutasController(
            LimitadorPorCliente limitador,
            RegistroAccesos registroAccesos,
            ValidadorPeticionRuta validador,
            RutasService servicio) {
        this.limitador = limitador;
        this.registroAccesos = registroAccesos;
        this.validador = validador;
        this.servicio = servicio;
    }

    // El cuerpo llega como texto: lo lee ValidadorPeticionRuta, que decide qué es válido (P1).
    @PostMapping(path = "/api/rutas", produces = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<?> calcular(
            @RequestBody(required = false) String cuerpo, HttpServletRequest peticionHttp) {
        // La clave del cliente es la IP de la conexión, no X-Forwarded-For, que el cliente puede
        // falsear para no llegar nunca al límite.
        String ip = peticionHttp.getRemoteAddr();
        LimitadorPorCliente.Decision decision = limitador.registrar(ip);
        if (!decision.permitida()) {
            registroAccesos.rechazoPorLimite(ip);
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .header(HttpHeaders.RETRY_AFTER, Long.toString(decision.reintentarEnS()))
                    .body(RutasControllerAdvice.ErrorResponse.demasiadasPeticiones());
        }
        PeticionRuta peticion = validador.validar(cuerpo);
        return ResponseEntity.ok(servicio.calcular(peticion));
    }
}

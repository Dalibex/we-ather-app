package es.uma.weather.rutas;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Traduce los errores del cálculo de rutas a respuestas JSON {@code {"codigo", "mensaje"}}. Ningún
 * mensaje ni log lleva el origen o el destino.
 */
@RestControllerAdvice(assignableTypes = RutasController.class)
class RutasControllerAdvice {

    private static final Logger LOG = LoggerFactory.getLogger(RutasControllerAdvice.class);

    record ErrorResponse(String codigo, String mensaje) {}

    @ExceptionHandler(FueraDeMalagaException.class)
    ResponseEntity<ErrorResponse> fueraDeMalaga(FueraDeMalagaException e) {
        return error(HttpStatus.BAD_REQUEST, "FUERA_DE_MALAGA", e.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<ErrorResponse> datosInvalidos(IllegalArgumentException e) {
        return error(HttpStatus.BAD_REQUEST, "DATOS_INVALIDOS", e.getMessage());
    }

    // El mensaje de Jackson puede citar parte del cuerpo (las coordenadas): no se devuelve.
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ErrorResponse> cuerpoIlegible(HttpMessageNotReadableException e) {
        return error(
                HttpStatus.BAD_REQUEST,
                "DATOS_INVALIDOS",
                "El cuerpo debe ser {\"origen\": {\"lat\", \"lon\"}, \"destino\": {\"lat\", \"lon\"}}");
    }

    @ExceptionHandler(RutaNoEncontradaException.class)
    ResponseEntity<ErrorResponse> sinRuta(RutaNoEncontradaException e) {
        return error(HttpStatus.UNPROCESSABLE_CONTENT, "RUTA_NO_ENCONTRADA", e.getMessage());
    }

    @ExceptionHandler(OsrmNoDisponibleException.class)
    ResponseEntity<ErrorResponse> osrmNoDisponible(OsrmNoDisponibleException e) {
        LOG.warn("No se pudieron calcular las rutas: {}", e.getMessage());
        return error(
                HttpStatus.SERVICE_UNAVAILABLE,
                "CALCULO_NO_DISPONIBLE",
                "El cálculo de rutas no está disponible ahora mismo; inténtalo de nuevo más tarde");
    }

    @ExceptionHandler(MapaDeCalorNoDisponibleException.class)
    ResponseEntity<ErrorResponse> sinMapa(MapaDeCalorNoDisponibleException e) {
        LOG.warn(e.getMessage());
        return error(HttpStatus.SERVICE_UNAVAILABLE, "MAPA_NO_DISPONIBLE", e.getMessage());
    }

    private static ResponseEntity<ErrorResponse> error(
            HttpStatus estado, String codigo, String mensaje) {
        return ResponseEntity.status(estado).body(new ErrorResponse(codigo, mensaje));
    }
}

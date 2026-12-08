package es.uma.weather.rutas;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Traduce los errores del cálculo de rutas a respuestas JSON {@code {"codigo", "mensaje"}}.
 *
 * <p>PV-4: los mensajes son fijos; nunca llevan trazas, nombres de clases, la URL de OSRM ni las
 * coordenadas. PP-4: lo que se registra tampoco lleva las coordenadas.
 */
@RestControllerAdvice(assignableTypes = RutasController.class)
class RutasControllerAdvice {

    private static final Logger LOG = LoggerFactory.getLogger(RutasControllerAdvice.class);

    record ErrorResponse(String codigo, String mensaje) {

        static ErrorResponse demasiadasPeticiones() {
            return new ErrorResponse(
                    "DEMASIADAS_PETICIONES",
                    "Has hecho demasiadas peticiones de rutas. Vuelve a intentarlo en unos"
                            + " segundos");
        }
    }

    static final String MENSAJE_NO_DISPONIBLE =
            "El cálculo de rutas no está disponible en este momento. Inténtalo de nuevo más tarde";

    @ExceptionHandler(PeticionInvalidaException.class)
    ResponseEntity<ErrorResponse> peticionInvalida(PeticionInvalidaException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse("DATOS_INVALIDOS", e.getMessage()));
    }

    // Por si el cuerpo no se puede leer como texto (codificación no válida...).
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ErrorResponse> cuerpoIlegible(HttpMessageNotReadableException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(
                        new ErrorResponse(
                                "DATOS_INVALIDOS", ValidadorPeticionRuta.MENSAJE_JSON_MAL_FORMADO));
    }

    @ExceptionHandler(OsrmNoDisponibleException.class)
    ResponseEntity<ErrorResponse> osrmNoDisponible(OsrmNoDisponibleException e) {
        // El motivo nunca lleva la URL ni las coordenadas (OsrmCliente).
        LOG.warn("Cálculo de rutas no disponible: {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new ErrorResponse("RUTAS_NO_DISPONIBLES", MENSAJE_NO_DISPONIBLE));
    }

    @ExceptionHandler(MapaCalorNoDisponibleException.class)
    ResponseEntity<ErrorResponse> mapaCalorNoDisponible(MapaCalorNoDisponibleException e) {
        LOG.warn("Cálculo de rutas no disponible: {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new ErrorResponse("RUTAS_NO_DISPONIBLES", MENSAJE_NO_DISPONIBLE));
    }

    // Cualquier otro fallo: el mensaje y la traza de una excepción ajena podrían llevar las
    // coordenadas, así que solo se registra su tipo.
    @ExceptionHandler(Exception.class)
    ResponseEntity<ErrorResponse> errorInesperado(Exception e) {
        LOG.error("Error inesperado al calcular rutas ({})", e.getClass().getName());
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorResponse("ERROR_INTERNO", "No se han podido calcular las rutas"));
    }
}

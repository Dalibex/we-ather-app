package es.uma.weather.rutas;

import java.util.List;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Rutas a pie entre dos puntos de Málaga. Es público: se usa sin cuenta ni sesión iniciada. */
@RestController
class RutasController {

    private final ServicioRutas servicio;

    RutasController(ServicioRutas servicio) {
        this.servicio = servicio;
    }

    @PostMapping("/api/rutas")
    RutasResponse calcular(@RequestBody RutasRequest peticion) {
        if (peticion == null) {
            throw new IllegalArgumentException("Faltan el origen y el destino");
        }
        return new RutasResponse(
                servicio.calcular(
                        PuntoRequest.aCoordenada(peticion.origen(), "origen"),
                        PuntoRequest.aCoordenada(peticion.destino(), "destino")));
    }

    record RutasRequest(PuntoRequest origen, PuntoRequest destino) {}

    record PuntoRequest(Double lat, Double lon) {

        static Coordenada aCoordenada(PuntoRequest punto, String nombre) {
            if (punto == null || punto.lat() == null || punto.lon() == null) {
                throw new IllegalArgumentException(
                        "Faltan la latitud (lat) o la longitud (lon) del " + nombre);
            }
            return new Coordenada(punto.lat(), punto.lon());
        }
    }

    record RutasResponse(List<Ruta> rutas) {

        RutasResponse {
            rutas = List.copyOf(rutas);
        }
    }
}

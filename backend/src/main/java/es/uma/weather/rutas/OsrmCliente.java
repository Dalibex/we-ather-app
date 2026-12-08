package es.uma.weather.rutas;

import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Pide a OSRM, alojado por WEather, las alternativas a pie entre dos puntos, con su distancia,
 * duración, geometría y maniobras. Cualquier fallo de OSRM (no responde, tarda más que el timeout,
 * responde un error o algo que no se entiende) se convierte en {@link OsrmNoDisponibleException}.
 */
@Component
class OsrmCliente {

    /** Códigos de OSRM que significan que no hay ruta, no que OSRM falle. */
    private static final Set<String> SIN_RUTA = Set.of("NoRoute", "NoSegment");

    private final RestClient restClient;
    private final JsonMapper jsonMapper;
    private final String urlBase;

    @Autowired
    OsrmCliente(RestClient.Builder builder, JsonMapper jsonMapper, RutasProperties properties) {
        Duration timeout = properties.osrm().timeout();
        JdkClientHttpRequestFactory fabrica =
                new JdkClientHttpRequestFactory(
                        HttpClient.newBuilder().connectTimeout(timeout).build());
        fabrica.setReadTimeout(timeout);
        this.restClient = builder.requestFactory(fabrica).build();
        this.jsonMapper = jsonMapper;
        this.urlBase = properties.osrm().url().replaceAll("/+$", "");
    }

    /**
     * @return las alternativas en el orden de OSRM (la primera es su ruta principal); al menos una
     * @throws RutaNoEncontradaException si OSRM no encuentra ninguna ruta a pie
     * @throws OsrmNoDisponibleException si OSRM falla
     */
    List<AlternativaOsrm> alternativas(Coordenada origen, Coordenada destino) {
        RespuestaHttp respuesta = pedir(url(origen, destino));
        if (respuesta.estado() >= 500) {
            throw new OsrmNoDisponibleException("OSRM respondió " + respuesta.estado());
        }
        JsonNode raiz;
        try {
            raiz = jsonMapper.readTree(respuesta.cuerpo());
        } catch (JacksonException e) {
            throw new OsrmNoDisponibleException("OSRM respondió algo que no es JSON");
        }
        String codigo = texto(raiz.path("code"));
        if (SIN_RUTA.contains(codigo)) {
            throw new RutaNoEncontradaException();
        }
        if (!"Ok".equals(codigo)) {
            throw new OsrmNoDisponibleException(
                    "OSRM rechazó la petición (" + respuesta.estado() + ", " + codigo + ")");
        }
        JsonNode rutas = raiz.path("routes");
        if (!rutas.isArray()) {
            throw new OsrmNoDisponibleException("La respuesta de OSRM no trae rutas");
        }
        if (rutas.isEmpty()) {
            throw new RutaNoEncontradaException();
        }
        List<AlternativaOsrm> alternativas = new ArrayList<>();
        for (JsonNode ruta : rutas) {
            alternativas.add(alternativa(ruta));
        }
        return alternativas;
    }

    private URI url(Coordenada origen, Coordenada destino) {
        return URI.create(
                String.format(
                        Locale.ROOT,
                        "%s/route/v1/foot/%.6f,%.6f;%.6f,%.6f"
                                + "?alternatives=3&steps=true&geometries=geojson&overview=full",
                        urlBase,
                        origen.lon(),
                        origen.lat(),
                        destino.lon(),
                        destino.lat()));
    }

    private RespuestaHttp pedir(URI url) {
        try {
            return restClient
                    .get()
                    .uri(url)
                    .exchange(
                            (peticion, respuesta) ->
                                    new RespuestaHttp(
                                            respuesta.getStatusCode().value(),
                                            new String(
                                                    respuesta.getBody().readAllBytes(),
                                                    StandardCharsets.UTF_8)));
        } catch (RestClientException | UncheckedIOException e) {
            // Sin la excepción original: su mensaje lleva la URL, con el origen y el destino.
            throw new OsrmNoDisponibleException(
                    "OSRM no responde (" + e.getClass().getSimpleName() + ")");
        }
    }

    private AlternativaOsrm alternativa(JsonNode ruta) {
        List<Coordenada> geometria = new ArrayList<>();
        JsonNode puntos = ruta.path("geometry").path("coordinates");
        for (JsonNode punto : puntos) {
            geometria.add(new Coordenada(numero(punto.path(1)), numero(punto.path(0))));
        }
        if (geometria.isEmpty()) {
            throw new OsrmNoDisponibleException("Una ruta de OSRM no trae geometría");
        }
        List<ManiobraOsrm> maniobras = new ArrayList<>();
        for (JsonNode tramo : ruta.path("legs")) {
            for (JsonNode paso : tramo.path("steps")) {
                JsonNode maniobra = paso.path("maneuver");
                JsonNode salida = maniobra.path("exit");
                maniobras.add(
                        new ManiobraOsrm(
                                texto(maniobra.path("type")),
                                maniobra.path("modifier").isString()
                                        ? maniobra.path("modifier").asString()
                                        : null,
                                salida.isIntegralNumber() ? salida.intValue() : null,
                                texto(paso.path("name")),
                                numero(paso.path("distance"))));
            }
        }
        return new AlternativaOsrm(
                numero(ruta.path("distance")), numero(ruta.path("duration")), geometria, maniobras);
    }

    private static double numero(JsonNode nodo) {
        if (!nodo.isNumber()) {
            throw new OsrmNoDisponibleException("A la respuesta de OSRM le falta un número");
        }
        return nodo.doubleValue();
    }

    private static String texto(JsonNode nodo) {
        return nodo.isString() ? nodo.asString() : "";
    }

    private record RespuestaHttp(int estado, String cuerpo) {}
}

package es.uma.weather.rutas;

import es.uma.weather.rutas.AlternativaOsrm.ManiobraOsrm;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Pide a OSRM las alternativas a pie entre dos puntos ({@code /route/v1/foot/...}).
 *
 * <p>PP-5: las coordenadas solo se envían a la URL de la configuración. El cliente HTTP es propio
 * (no el {@code RestClient.Builder} compartido, al que otra parte de la aplicación podría añadir
 * interceptores), no usa proxy y no sigue redirecciones, que podrían llevar la consulta a otro
 * servidor.
 *
 * <p>PR-4: el timeout cubre la consulta entera (conexión, cabeceras y cuerpo). Cualquier fallo se
 * convierte en {@link OsrmNoDisponibleException}, con un motivo que no incluye la URL ni las
 * coordenadas (PP-4).
 */
public class OsrmCliente implements AutoCloseable {

    private final HttpClient cliente;
    private final String urlBase;
    private final Duration timeout;
    private final JsonMapper jsonMapper;

    public OsrmCliente(RutasProperties.Osrm configuracion, JsonMapper jsonMapper) {
        this.timeout = configuracion.timeout();
        this.urlBase = configuracion.url().toString().replaceAll("/+$", "");
        this.jsonMapper = jsonMapper;
        this.cliente =
                HttpClient.newBuilder()
                        .connectTimeout(timeout)
                        .proxy(HttpClient.Builder.NO_PROXY)
                        .followRedirects(HttpClient.Redirect.NEVER)
                        .build();
    }

    /**
     * Las alternativas a pie de origen a destino, en el orden de OSRM (al menos una).
     *
     * @throws OsrmNoDisponibleException si OSRM no responde dentro del timeout, falla o su
     *     respuesta no tiene ninguna ruta
     */
    public List<AlternativaOsrm> alternativas(Coordenada origen, Coordenada destino) {
        URI uri =
                URI.create(
                        urlBase
                                + "/route/v1/foot/"
                                + origen.comoLonLat()
                                + ";"
                                + destino.comoLonLat()
                                + "?alternatives=3&steps=true&geometries=geojson");
        HttpRequest peticion =
                HttpRequest.newBuilder(uri)
                        .timeout(timeout)
                        .header("Accept", "application/json")
                        .GET()
                        .build();
        CompletableFuture<HttpResponse<String>> envio =
                cliente.sendAsync(
                        peticion, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        HttpResponse<String> respuesta;
        try {
            respuesta = envio.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            envio.cancel(true);
            throw new OsrmNoDisponibleException("OSRM no respondió dentro de su timeout");
        } catch (ExecutionException e) {
            throw new OsrmNoDisponibleException("No se pudo consultar OSRM");
        } catch (InterruptedException e) {
            envio.cancel(true);
            Thread.currentThread().interrupt();
            throw new OsrmNoDisponibleException("Consulta a OSRM interrumpida");
        }
        if (respuesta.statusCode() != 200) {
            throw new OsrmNoDisponibleException(
                    "OSRM respondió con el estado " + respuesta.statusCode());
        }
        return leer(respuesta.body());
    }

    private List<AlternativaOsrm> leer(String cuerpo) {
        try {
            JsonNode raiz = jsonMapper.readTree(cuerpo);
            if (raiz == null || !"Ok".equals(texto(raiz.get("code")))) {
                throw new OsrmNoDisponibleException("OSRM no encontró ninguna ruta");
            }
            JsonNode rutas = raiz.get("routes");
            if (rutas == null || !rutas.isArray() || rutas.isEmpty()) {
                throw new OsrmNoDisponibleException("OSRM no devolvió ninguna ruta");
            }
            List<AlternativaOsrm> alternativas = new ArrayList<>();
            for (JsonNode ruta : rutas) {
                alternativas.add(alternativa(ruta));
            }
            return alternativas;
        } catch (JacksonException | IllegalStateException e) {
            throw new OsrmNoDisponibleException(
                    "La respuesta de OSRM no tiene el formato esperado");
        }
    }

    private static AlternativaOsrm alternativa(JsonNode ruta) {
        List<Coordenada> geometria = new ArrayList<>();
        for (JsonNode punto : obligatorio(obligatorio(ruta, "geometry"), "coordinates")) {
            geometria.add(new Coordenada(numero(punto.get(1)), numero(punto.get(0))));
        }
        if (geometria.isEmpty()) {
            throw new IllegalStateException("Ruta sin geometría");
        }
        List<ManiobraOsrm> maniobras = new ArrayList<>();
        JsonNode tramos = ruta.get("legs");
        if (tramos != null) {
            for (JsonNode tramo : tramos) {
                JsonNode pasos = tramo.get("steps");
                if (pasos == null) {
                    continue;
                }
                for (JsonNode paso : pasos) {
                    JsonNode maniobra = obligatorio(paso, "maneuver");
                    JsonNode salida = maniobra.get("exit");
                    maniobras.add(
                            new ManiobraOsrm(
                                    texto(maniobra.get("type")),
                                    texto(maniobra.get("modifier")),
                                    salida != null && salida.isInt() ? salida.asInt() : null,
                                    texto(paso.get("name")),
                                    numero(paso.get("distance"))));
                }
            }
        }
        return new AlternativaOsrm(
                numero(ruta.get("distance")), numero(ruta.get("duration")), geometria, maniobras);
    }

    private static JsonNode obligatorio(JsonNode nodo, String campo) {
        JsonNode valor = nodo.get(campo);
        if (valor == null || valor.isNull()) {
            throw new IllegalStateException("Falta " + campo);
        }
        return valor;
    }

    private static double numero(JsonNode nodo) {
        if (nodo == null || !nodo.isNumber() || !Double.isFinite(nodo.asDouble())) {
            throw new IllegalStateException("Número no válido");
        }
        return nodo.asDouble();
    }

    private static String texto(JsonNode nodo) {
        return nodo == null || !nodo.isString() ? null : nodo.asString();
    }

    @Override
    public void close() {
        cliente.close();
    }
}

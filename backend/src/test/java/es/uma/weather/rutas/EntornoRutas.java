package es.uma.weather.rutas;

import es.uma.weather.heatmap.service.HeatmapSnapshot;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.bind.PropertySourcesPlaceholdersResolver;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;

/**
 * El endpoint de rutas montado con sus piezas reales, sin contexto de Spring: OSRM simulado con
 * MockWebServer, un mapa de calor de prueba que cuenta sus lecturas y un reloj manual.
 *
 * <p>Los parámetros son los de application.yaml; solo cambia la URL de OSRM, que apunta al servidor
 * simulado.
 */
final class EntornoRutas implements AutoCloseable {

    // MockWebServer anota cada petición que recibe (con su URL, que lleva las coordenadas) en el
    // log de java.util.logging. Ese log es del doble de prueba, no de la aplicación: se silencia
    // para que no se confunda con los logs que comprueban las pruebas. Referencia fuerte para que
    // el recolector no descarte la configuración.
    private static final Logger LOG_MOCKWEBSERVER = Logger.getLogger(MockWebServer.class.getName());

    static {
        LOG_MOCKWEBSERVER.setLevel(Level.WARNING);
    }

    final MockWebServer osrm = new MockWebServer();
    final RelojManual reloj = new RelojManual(Instant.parse("2026-07-20T12:00:00Z"));
    final AtomicInteger lecturasMapa = new AtomicInteger();
    final RutasProperties propiedades;
    final MockMvc mvc;
    private final OsrmCliente osrmCliente;
    private volatile Optional<HeatmapSnapshot> mapa = Optional.of(RespuestasOsrm.MAPA);

    EntornoRutas() throws IOException {
        osrm.start();
        RutasProperties configuradas = propiedadesDeApplicationYaml();
        propiedades =
                new RutasProperties(
                        new RutasProperties.Osrm(
                                osrm.url("/").uri(), configuradas.osrm().timeout()),
                        configuradas.pesoEquilibrada(),
                        configuradas.tiempoMaximoRespuesta(),
                        configuradas.limiteMalaga(),
                        configuradas.limitePeticiones());
        JsonMapper jsonMapper = JsonMapper.builder().build();
        osrmCliente = new OsrmCliente(propiedades.osrm(), jsonMapper);
        FuenteMapaCalor fuente =
                () -> {
                    lecturasMapa.incrementAndGet();
                    return mapa;
                };
        RutasController controller =
                new RutasController(
                        new LimitadorPorCliente(propiedades.limitePeticiones(), reloj),
                        new RegistroAccesos(reloj),
                        new ValidadorPeticionRuta(jsonMapper, propiedades.limiteMalaga()),
                        new RutasService(osrmCliente, fuente, propiedades.pesoEquilibrada()));
        mvc =
                MockMvcBuilders.standaloneSetup(controller)
                        .setControllerAdvice(new RutasControllerAdvice())
                        .build();
    }

    static RutasProperties propiedadesDeApplicationYaml() throws IOException {
        var sources =
                new YamlPropertySourceLoader()
                        .load("application", new ClassPathResource("application.yaml"));
        Binder binder =
                new Binder(
                        ConfigurationPropertySources.from(sources),
                        new PropertySourcesPlaceholdersResolver(sources));
        return binder.bind("weather.rutas", RutasProperties.class).get();
    }

    /** OSRM responde siempre con las tres alternativas de {@link RespuestasOsrm}. */
    EntornoRutas conTresAlternativas(int respuestas) {
        for (int i = 0; i < respuestas; i++) {
            osrm.enqueue(osrmResponde(RespuestasOsrm.tresAlternativas()));
        }
        return this;
    }

    void sinMapaDeCalor() {
        mapa = Optional.empty();
    }

    static MockResponse osrmResponde(String cuerpo) {
        return new MockResponse().setHeader("Content-Type", "application/json").setBody(cuerpo);
    }

    static String cuerpo(double latOrigen, double lonOrigen, double latDestino, double lonDestino) {
        return """
               {"origen":{"lat":%s,"lon":%s},"destino":{"lat":%s,"lon":%s}}"""
                .formatted(latOrigen, lonOrigen, latDestino, lonDestino);
    }

    /** El ejemplo del contrato (RF-1): de la plaza de la Constitución a la Malagueta. */
    static String cuerpoValido() {
        return cuerpo(36.7213, -4.4214, 36.7196, -4.4100);
    }

    @Override
    public void close() throws IOException {
        osrmCliente.close();
        osrm.shutdown();
    }
}

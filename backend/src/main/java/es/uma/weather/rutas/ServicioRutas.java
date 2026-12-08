package es.uma.weather.rutas;

import es.uma.weather.heatmap.service.HeatmapReader;
import es.uma.weather.heatmap.service.HeatmapSnapshot;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Calcula la ruta corta, la fresca y la equilibrada entre dos puntos de Málaga. El origen y el
 * destino solo viven durante la petición: no se guardan ni se registran.
 */
@Service
class ServicioRutas {

    private static final Logger LOG = LoggerFactory.getLogger(ServicioRutas.class);

    private final OsrmCliente osrm;
    private final HeatmapReader mapas;
    private final CalculadoraExposicion calculadora;
    private final RutasProperties properties;

    ServicioRutas(
            OsrmCliente osrm,
            HeatmapReader mapas,
            CalculadoraExposicion calculadora,
            RutasProperties properties) {
        this.osrm = osrm;
        this.mapas = mapas;
        this.calculadora = calculadora;
        this.properties = properties;
    }

    /**
     * @return las rutas CORTA, FRESCA y EQUILIBRADA, en ese orden
     * @throws FueraDeMalagaException si el origen o el destino está fuera de Málaga
     * @throws MapaDeCalorNoDisponibleException si todavía no se ha generado ningún mapa de calor
     */
    List<Ruta> calcular(Coordenada origen, Coordenada destino) {
        long inicio = System.nanoTime();
        comprobarEnMalaga(origen, "origen");
        comprobarEnMalaga(destino, "destino");
        HeatmapSnapshot mapa = mapas.latest().orElseThrow(MapaDeCalorNoDisponibleException::new);

        List<SelectorRutas.Evaluada> evaluadas =
                osrm.alternativas(origen, destino).stream()
                        .map(
                                a ->
                                        new SelectorRutas.Evaluada(
                                                a, calculadora.exposicion(a.geometria(), mapa)))
                        .toList();
        Map<TipoRuta, SelectorRutas.Evaluada> elegidas =
                SelectorRutas.elegir(evaluadas, properties.pesoEquilibrada());
        List<Ruta> rutas =
                elegidas.entrySet().stream().map(e -> ruta(e.getKey(), e.getValue())).toList();

        Duration tiempo = Duration.ofNanos(System.nanoTime() - inicio);
        if (tiempo.compareTo(properties.tiempoMaximoRespuesta()) > 0) {
            LOG.warn(
                    "El cálculo de rutas tardó {} ms, más que el máximo de {} ms",
                    tiempo.toMillis(),
                    properties.tiempoMaximoRespuesta().toMillis());
        }
        return rutas;
    }

    private void comprobarEnMalaga(Coordenada punto, String nombre) {
        if (!properties.areaMalaga().contiene(punto)) {
            throw new FueraDeMalagaException(nombre);
        }
    }

    private static Ruta ruta(TipoRuta tipo, SelectorRutas.Evaluada evaluada) {
        AlternativaOsrm alternativa = evaluada.alternativa();
        long tiempoMin = Math.round(alternativa.duracionS() / 60);
        if (tiempoMin == 0 && alternativa.duracionS() > 0) {
            tiempoMin = 1;
        }
        return new Ruta(
                tipo,
                Math.round(alternativa.distanciaM()),
                tiempoMin,
                (int) Math.round(evaluada.exposicion()),
                alternativa.maniobras().stream().map(TraductorManiobras::traducir).toList());
    }
}

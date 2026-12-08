package es.uma.weather.rutas;

import es.uma.weather.heatmap.service.HeatmapSnapshot;
import java.util.List;
import java.util.Map;

/**
 * Calcula las tres rutas de una petición ya validada.
 *
 * <p>Solo recibe el origen y el destino, nunca quién pide la ruta: la consulta no se puede asociar
 * a ninguna cuenta (PP-2). No escribe en la base de datos (PP-3) ni registra las coordenadas
 * (PP-4).
 */
public class RutasService {

    private final OsrmCliente osrm;
    private final FuenteMapaCalor fuenteMapaCalor;
    private final SelectorRutas selector;

    public RutasService(OsrmCliente osrm, FuenteMapaCalor fuenteMapaCalor, double pesoEquilibrada) {
        this.osrm = osrm;
        this.fuenteMapaCalor = fuenteMapaCalor;
        this.selector = new SelectorRutas(pesoEquilibrada);
    }

    /**
     * @throws MapaCalorNoDisponibleException si todavía no se ha generado ningún mapa de calor
     * @throws OsrmNoDisponibleException si OSRM no da las alternativas
     */
    public RutasResponse calcular(PeticionRuta peticion) {
        // El mapa primero: sin él no se puede estimar la exposición y no hace falta llamar a OSRM.
        HeatmapSnapshot mapa =
                fuenteMapaCalor.ultimo().orElseThrow(MapaCalorNoDisponibleException::new);
        List<SelectorRutas.Evaluada> alternativas =
                osrm.alternativas(peticion.origen(), peticion.destino()).stream()
                        .map(
                                alternativa ->
                                        new SelectorRutas.Evaluada(
                                                alternativa,
                                                CalculadorExposicion.exposicion(
                                                        alternativa.geometria(), mapa)))
                        .toList();
        Map<TipoRuta, SelectorRutas.Evaluada> elegidas = selector.elegir(alternativas);
        return new RutasResponse(
                elegidas.entrySet().stream().map(e -> ruta(e.getKey(), e.getValue())).toList());
    }

    private static RutasResponse.Ruta ruta(TipoRuta tipo, SelectorRutas.Evaluada elegida) {
        AlternativaOsrm alternativa = elegida.alternativa();
        return new RutasResponse.Ruta(
                tipo,
                Math.round(alternativa.distanciaM()),
                Math.round(alternativa.duracionS() / 60),
                (int) Math.round(elegida.exposicion()),
                TraductorManiobras.pasos(alternativa.maniobras()));
    }
}

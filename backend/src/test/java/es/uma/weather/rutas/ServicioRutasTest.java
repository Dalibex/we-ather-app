package es.uma.weather.rutas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import es.uma.weather.heatmap.service.HeatmapReader;
import es.uma.weather.heatmap.service.HeatmapSnapshot;
import es.uma.weather.heatmap.service.ZoneHeat;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
@DisplayName("ServicioRutas")
class ServicioRutasTest {

    private static final HeatmapSnapshot MAPA =
            new HeatmapSnapshot(
                    List.of(new ZoneHeat("Centro", 36.72, -4.42, 60)),
                    Instant.EPOCH,
                    Instant.EPOCH);

    private static ServicioRutas servicio(RutasProperties properties, List<AlternativaOsrm> rutas) {
        OsrmCliente osrm = mock(OsrmCliente.class);
        when(osrm.alternativas(Osrm.ORIGEN, Osrm.DESTINO)).thenReturn(rutas);
        HeatmapReader mapas = mock(HeatmapReader.class);
        when(mapas.latest()).thenReturn(Optional.of(MAPA));
        return new ServicioRutas(osrm, mapas, new CalculadoraExposicion(properties), properties);
    }

    private static AlternativaOsrm alternativa(double distanciaM, double duracionS) {
        return new AlternativaOsrm(
                distanciaM,
                duracionS,
                List.of(Osrm.ORIGEN, Osrm.DESTINO),
                List.of(new ManiobraOsrm("arrive", null, null, "", 0)));
    }

    @Test
    @DisplayName("redondea la distancia a metros y la duración a minutos (al menos 1)")
    void redondeaElResumen() {
        RutasProperties properties = Osrm.properties("http://osrm.test", Duration.ofSeconds(2));

        List<Ruta> rutas =
                servicio(properties, List.of(alternativa(1250.6, 929), alternativa(20.2, 14)))
                        .calcular(Osrm.ORIGEN, Osrm.DESTINO);

        assertThat(rutas).extracting(Ruta::tipo).containsExactly(TipoRuta.values());
        Ruta corta = rutas.get(0);
        assertThat(corta.distanciaM()).isEqualTo(20);
        assertThat(corta.tiempoMin()).isEqualTo(1);
        assertThat(corta.exposicion()).isEqualTo(60);
        assertThat(rutas.get(1).distanciaM()).isEqualTo(20);
    }

    @Test
    @DisplayName("si tarda más que el máximo lo avisa en el log, sin las coordenadas")
    void avisaSiTardaDemasiado(CapturedOutput salida) {
        RutasProperties lentas =
                new RutasProperties(
                        new RutasProperties.Osrm("http://osrm.test", Duration.ofNanos(1)),
                        0.5,
                        Duration.ofNanos(2),
                        25,
                        Osrm.AREA);

        servicio(lentas, List.of(alternativa(1250.6, 929))).calcular(Osrm.ORIGEN, Osrm.DESTINO);

        assertThat(salida.getAll())
                .contains("El cálculo de rutas tardó")
                .doesNotContain("36.72", "4.42", "4.41");
    }
}

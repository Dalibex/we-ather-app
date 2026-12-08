package es.uma.weather.rutas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** RF-5: índice de exposición de una ruta con el mapa de {@link RespuestasOsrm#MAPA}. */
@DisplayName("CalculadorExposicion")
class CalculadorExposicionTest {

    private static final double LON = RespuestasOsrm.LON;

    private static double exposicion(Coordenada... puntos) {
        return CalculadorExposicion.exposicion(List.of(puntos), RespuestasOsrm.MAPA);
    }

    @Test
    void unaRutaSoloPorZonasFrescasTieneMenosExposicionQueUnaPorZonasCalurosas() {
        double fresca = exposicion(new Coordenada(36.70, LON), new Coordenada(36.71, LON));
        double calurosa = exposicion(new Coordenada(36.73, LON), new Coordenada(36.74, LON));

        assertThat(fresca).isEqualTo(10, within(1e-9));
        assertThat(calurosa).isEqualTo(90, within(1e-9));
        assertThat(fresca).isLessThan(calurosa);
    }

    @Test
    void ponderaCadaTramoPorSuLongitud() {
        // Un tramo fresco de 0,01° y uno caluroso de 0,03°: (10 × 1 + 90 × 3) / 4 = 70.
        double indice =
                exposicion(
                        new Coordenada(36.705, LON),
                        new Coordenada(36.715, LON),
                        new Coordenada(36.745, LON));

        assertThat(indice).isEqualTo(70, within(0.01));
    }

    @Test
    void unaRutaDeLongitudCeroUsaElCalorDeSuPunto() {
        assertThat(exposicion(new Coordenada(36.74, LON), new Coordenada(36.74, LON)))
                .isEqualTo(90);
        assertThat(exposicion(new Coordenada(36.70, LON))).isEqualTo(10);
    }

    @Test
    void elIndiceVaDe0A100() {
        double indice = exposicion(new Coordenada(36.60, -4.65), new Coordenada(36.85, -4.25));

        assertThat(indice).isBetween(0.0, 100.0);
    }

    @Test
    void midiendoDistancias() {
        // 0,01° de latitud son unos 1112 m.
        assertThat(
                        CalculadorExposicion.distanciaM(
                                new Coordenada(36.70, LON), new Coordenada(36.71, LON)))
                .isEqualTo(1112, within(1.0));
    }
}

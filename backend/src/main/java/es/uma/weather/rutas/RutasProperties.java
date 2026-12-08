package es.uma.weather.rutas;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Parámetros del cálculo de rutas ({@code weather.rutas} en application.yaml).
 *
 * @param osrm servidor OSRM que calcula las alternativas a pie
 * @param pesoEquilibrada peso de la distancia en el coste de la ruta equilibrada, entre 0 y 1; el
 *     de la exposición es {@code 1 - pesoEquilibrada}
 * @param tiempoMaximoRespuesta tiempo máximo que debería tardar una petición; si se supera, se
 *     avisa en el log. Tiene que ser mayor que el timeout de OSRM
 * @param tramoMaximoExposicionM longitud máxima, en metros, de los tramos en los que se divide la
 *     geometría para estimar la exposición; mayor que cero
 * @param areaMalaga recuadro en el que tienen que estar el origen y el destino
 */
@ConfigurationProperties("weather.rutas")
public record RutasProperties(
        Osrm osrm,
        double pesoEquilibrada,
        Duration tiempoMaximoRespuesta,
        double tramoMaximoExposicionM,
        AreaMalaga areaMalaga) {

    public RutasProperties {
        if (osrm == null) {
            throw new IllegalArgumentException(
                    "Falta la configuración de OSRM (weather.rutas.osrm)");
        }
        if (!(pesoEquilibrada >= 0 && pesoEquilibrada <= 1)) {
            throw new IllegalArgumentException("pesoEquilibrada debe estar entre 0 y 1");
        }
        if (tiempoMaximoRespuesta == null || !tiempoMaximoRespuesta.isPositive()) {
            throw new IllegalArgumentException("tiempoMaximoRespuesta debe ser mayor que cero");
        }
        if (osrm.timeout().compareTo(tiempoMaximoRespuesta) >= 0) {
            throw new IllegalArgumentException(
                    "El timeout de OSRM debe ser menor que tiempoMaximoRespuesta");
        }
        if (!(tramoMaximoExposicionM > 0)) {
            throw new IllegalArgumentException("tramoMaximoExposicionM debe ser mayor que cero");
        }
        if (areaMalaga == null) {
            throw new IllegalArgumentException(
                    "Falta el recuadro de Málaga (weather.rutas.area-malaga)");
        }
    }

    /**
     * @param url URL base del OSRM de WEather, sin {@code /route/v1/...}
     * @param timeout tiempo máximo de espera de cada petición a OSRM (conexión y respuesta)
     */
    public record Osrm(String url, Duration timeout) {

        public Osrm {
            if (url == null || url.isBlank()) {
                throw new IllegalArgumentException("Falta la URL de OSRM (weather.rutas.osrm.url)");
            }
            if (timeout == null || !timeout.isPositive()) {
                throw new IllegalArgumentException("El timeout de OSRM debe ser mayor que cero");
            }
        }
    }

    /** Recuadro (en grados WGS84) que se acepta como Málaga para el origen y el destino. */
    public record AreaMalaga(double sur, double oeste, double norte, double este) {

        public AreaMalaga {
            if (!(sur < norte) || !(oeste < este)) {
                throw new IllegalArgumentException(
                        "El recuadro de Málaga necesita sur < norte y oeste < este");
            }
        }

        boolean contiene(Coordenada punto) {
            return punto.lat() >= sur
                    && punto.lat() <= norte
                    && punto.lon() >= oeste
                    && punto.lon() <= este;
        }
    }
}

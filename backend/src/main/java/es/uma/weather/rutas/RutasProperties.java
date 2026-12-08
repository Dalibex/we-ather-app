package es.uma.weather.rutas;

import java.net.URI;
import java.time.Duration;
import java.util.Objects;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Parámetros del cálculo de rutas ({@code weather.rutas} en application.yaml). Los valores son los
 * del bloque de requisitos y los parámetros de los patrones de {@code security-dsm.puml}.
 *
 * @param osrm dónde está el OSRM alojado por WEather y cuánto se le espera
 * @param pesoEquilibrada peso de la distancia en el coste de la ruta equilibrada (0 a 1); la
 *     exposición pesa {@code 1 - pesoEquilibrada}
 * @param tiempoMaximoRespuesta tiempo máximo de respuesta del endpoint; el timeout de OSRM tiene
 *     que ser menor
 * @param limiteMalaga rectángulo dentro del que deben estar el origen y el destino (P1)
 * @param limitePeticiones peticiones máximas de cada cliente por ventana fija (P3)
 */
@ConfigurationProperties("weather.rutas")
public record RutasProperties(
        Osrm osrm,
        double pesoEquilibrada,
        Duration tiempoMaximoRespuesta,
        LimiteMalaga limiteMalaga,
        LimitePeticiones limitePeticiones) {

    public RutasProperties {
        Objects.requireNonNull(osrm, "Falta weather.rutas.osrm");
        Objects.requireNonNull(limiteMalaga, "Falta weather.rutas.limite-malaga");
        Objects.requireNonNull(limitePeticiones, "Falta weather.rutas.limite-peticiones");
        if (pesoEquilibrada < 0 || pesoEquilibrada > 1) {
            throw new IllegalArgumentException("weather.rutas.peso-equilibrada debe ir de 0 a 1");
        }
        if (!positiva(tiempoMaximoRespuesta)) {
            throw new IllegalArgumentException(
                    "weather.rutas.tiempo-maximo-respuesta debe ser mayor que cero");
        }
        // Si OSRM pudiera tardar más que el tiempo máximo, el fallo de OSRM no se respondería a
        // tiempo (PR-4).
        if (osrm.timeout().compareTo(tiempoMaximoRespuesta) >= 0) {
            throw new IllegalArgumentException(
                    "El timeout de OSRM debe ser menor que el tiempo máximo de respuesta");
        }
    }

    /**
     * @param url URL base del OSRM alojado por WEather (http o https); la única a la que se envían
     *     las coordenadas
     * @param timeout tiempo máximo de espera de cada consulta a OSRM, conexión incluida
     */
    public record Osrm(URI url, Duration timeout) {

        public Osrm {
            Objects.requireNonNull(url, "Falta weather.rutas.osrm.url");
            if (!url.isAbsolute()
                    || url.getHost() == null
                    || !("http".equals(url.getScheme()) || "https".equals(url.getScheme()))) {
                throw new IllegalArgumentException(
                        "weather.rutas.osrm.url debe ser una URL http o https absoluta");
            }
            if (!positiva(timeout)) {
                throw new IllegalArgumentException(
                        "weather.rutas.osrm.timeout debe ser mayor que cero");
            }
        }
    }

    /** LIMITE_MALAGA del DSM: el mismo rectángulo que {@code es.uma.weather.mapa.Tesela}. */
    public record LimiteMalaga(double oeste, double este, double sur, double norte) {

        public LimiteMalaga {
            if (!(oeste < este) || !(sur < norte)) {
                throw new IllegalArgumentException(
                        "weather.rutas.limite-malaga: oeste < este y sur < norte");
            }
        }

        /** Si el punto está dentro del rectángulo, bordes incluidos. */
        boolean contiene(Coordenada punto) {
            return punto.lat() >= sur
                    && punto.lat() <= norte
                    && punto.lon() >= oeste
                    && punto.lon() <= este;
        }
    }

    /**
     * @param maxPeticiones peticiones de un mismo cliente que se atienden en cada ventana
     * @param ventana duración de la ventana fija
     */
    public record LimitePeticiones(int maxPeticiones, Duration ventana) {

        public LimitePeticiones {
            if (maxPeticiones <= 0) {
                throw new IllegalArgumentException(
                        "weather.rutas.limite-peticiones.max-peticiones debe ser mayor que cero");
            }
            if (!positiva(ventana)) {
                throw new IllegalArgumentException(
                        "weather.rutas.limite-peticiones.ventana debe ser mayor que cero");
            }
        }
    }

    private static boolean positiva(Duration duracion) {
        return duracion != null && !duracion.isZero() && !duracion.isNegative();
    }
}

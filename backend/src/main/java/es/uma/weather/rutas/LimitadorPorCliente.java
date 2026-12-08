package es.uma.weather.rutas;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * P3 Limitación de peticiones: cuenta las peticiones de cada cliente en ventanas fijas (PR-1) y
 * dice cuándo hay que rechazarlas (PR-2). Cada cliente tiene su propia ventana, así que uno que
 * supera el límite no afecta a los demás, y al acabar su ventana vuelve a ser atendido (PR-3).
 *
 * <p>Las peticiones rechazadas no cuentan: el cliente no alarga su bloqueo insistiendo.
 */
public class LimitadorPorCliente {

    /**
     * @param permitida si la petición se atiende
     * @param reintentarEnS segundos hasta que acaba la ventana (cabecera Retry-After); 0 si se
     *     atiende
     */
    public record Decision(boolean permitida, long reintentarEnS) {}

    private record Ventana(Instant inicio, int peticiones) {}

    private final int maxPeticiones;
    private final Duration ventana;
    private final Clock reloj;
    private final Map<String, Ventana> ventanas = new HashMap<>();
    private Instant proximaLimpieza;

    public LimitadorPorCliente(RutasProperties.LimitePeticiones limite, Clock reloj) {
        this.maxPeticiones = limite.maxPeticiones();
        this.ventana = limite.ventana();
        this.reloj = reloj;
        this.proximaLimpieza = reloj.instant().plus(ventana);
    }

    /**
     * Registra una petición del cliente si cabe en su límite.
     *
     * @param cliente la clave del cliente: la dirección IP de la conexión
     */
    public synchronized Decision registrar(String cliente) {
        Instant ahora = reloj.instant();
        olvidarVentanasTerminadas(ahora);
        Ventana actual = ventanas.get(cliente);
        if (actual == null || !ahora.isBefore(fin(actual))) {
            actual = new Ventana(ahora, 0);
        }
        if (actual.peticiones() >= maxPeticiones) {
            ventanas.put(cliente, actual);
            return new Decision(false, segundosHasta(ahora, fin(actual)));
        }
        ventanas.put(cliente, new Ventana(actual.inicio(), actual.peticiones() + 1));
        return new Decision(true, 0);
    }

    /** Sin esto, el mapa crecería con cada IP distinta que haya hecho alguna petición. */
    private void olvidarVentanasTerminadas(Instant ahora) {
        if (ahora.isBefore(proximaLimpieza)) {
            return;
        }
        ventanas.values().removeIf(v -> !ahora.isBefore(fin(v)));
        proximaLimpieza = ahora.plus(ventana);
    }

    private Instant fin(Ventana v) {
        return v.inicio().plus(ventana);
    }

    /** Redondea hacia arriba, y como mínimo 1: Retry-After: 0 invitaría a reintentar ya. */
    private static long segundosHasta(Instant ahora, Instant fin) {
        long milisegundos = Duration.between(ahora, fin).toMillis();
        return Math.max(1, (milisegundos + 999) / 1000);
    }
}

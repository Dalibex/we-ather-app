package es.uma.weather.rutas;

import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Registro de accesos del cálculo de rutas (PR-5): fecha, acción y dirección IP. Nunca recibe el
 * origen ni el destino, así que no los puede escribir (PP-4).
 *
 * <p>Se escribe en el logger {@value #NOMBRE}, separado del resto de logs para poder llevarlo a su
 * propio destino.
 */
public class RegistroAccesos {

    static final String NOMBRE = "es.uma.weather.accesos";
    static final String ACCION_RECHAZO_POR_LIMITE = "RUTAS_RECHAZADA_POR_LIMITE";

    private static final Logger REGISTRO = LoggerFactory.getLogger(NOMBRE);

    private final Clock reloj;

    public RegistroAccesos(Clock reloj) {
        this.reloj = reloj;
    }

    /** Una petición rechazada por superar el límite de peticiones. */
    public void rechazoPorLimite(String ip) {
        REGISTRO.warn("fecha={} accion={} ip={}", reloj.instant(), ACCION_RECHAZO_POR_LIMITE, ip);
    }
}

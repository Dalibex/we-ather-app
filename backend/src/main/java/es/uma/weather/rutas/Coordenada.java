package es.uma.weather.rutas;

import java.math.BigDecimal;

/** Un punto en grados decimales (WGS 84). */
public record Coordenada(double lat, double lon) {

    /** El punto en el formato {@code lon,lat} que piden las URL de OSRM. */
    String comoLonLat() {
        return BigDecimal.valueOf(lon).toPlainString()
                + ","
                + BigDecimal.valueOf(lat).toPlainString();
    }
}

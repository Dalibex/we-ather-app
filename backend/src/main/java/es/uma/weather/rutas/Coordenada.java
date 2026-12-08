package es.uma.weather.rutas;

/** Un punto en grados WGS84. Su {@code toString} no muestra la posición, para no registrarla. */
record Coordenada(double lat, double lon) {

    private static final double RADIO_TIERRA_M = 6_371_008.8;

    Coordenada {
        if (!Double.isFinite(lat) || lat < -90 || lat > 90) {
            throw new IllegalArgumentException("La latitud debe estar entre -90 y 90");
        }
        if (!Double.isFinite(lon) || lon < -180 || lon > 180) {
            throw new IllegalArgumentException("La longitud debe estar entre -180 y 180");
        }
    }

    /** Distancia en metros hasta otro punto, por la fórmula del semiverseno (haversine). */
    double distanciaM(Coordenada otro) {
        double lat1 = Math.toRadians(lat);
        double lat2 = Math.toRadians(otro.lat);
        double dLat = lat2 - lat1;
        double dLon = Math.toRadians(otro.lon - lon);
        double h =
                Math.pow(Math.sin(dLat / 2), 2)
                        + Math.cos(lat1) * Math.cos(lat2) * Math.pow(Math.sin(dLon / 2), 2);
        return 2 * RADIO_TIERRA_M * Math.asin(Math.min(1, Math.sqrt(h)));
    }

    /** Punto de la recta entre este y otro, en la fracción {@code t} (0 = este, 1 = el otro). */
    Coordenada interpolar(Coordenada otro, double t) {
        return new Coordenada(lat + (otro.lat - lat) * t, lon + (otro.lon - lon) * t);
    }

    @Override
    public String toString() {
        return "Coordenada[oculta]";
    }
}

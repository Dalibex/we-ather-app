package es.uma.weather.rutas;

/**
 * Origen y destino de una petición ya validada. No se guardan en ningún sitio ni se registran: solo
 * viven mientras se atiende la petición (P2).
 */
public record PeticionRuta(Coordenada origen, Coordenada destino) {

    // El toString de un record mostraría las coordenadas si alguien lo registrara por error (PP-4).
    @Override
    public String toString() {
        return "PeticionRuta[origen=<oculto>, destino=<oculto>]";
    }
}

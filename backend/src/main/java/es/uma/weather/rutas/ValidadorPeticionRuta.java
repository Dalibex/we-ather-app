package es.uma.weather.rutas;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * P1 Validación de entradas: convierte el cuerpo de {@code POST /api/rutas} en un origen y un
 * destino, o lo rechaza antes de calcular nada.
 *
 * <p>Lee el JSON a mano, y no con un record y la conversión de Jackson, para no aceptar lo que
 * Jackson convertiría por su cuenta (un número escrito como texto, {@code null}...). Los mensajes
 * de error son fijos: nunca repiten lo que llegó en la petición (PV-4).
 */
public class ValidadorPeticionRuta {

    static final String MENSAJE_JSON_MAL_FORMADO = "El cuerpo de la petición no es un JSON válido";
    static final String MENSAJE_FORMATO =
            "La petición debe tener origen y destino, cada uno con lat y lon numéricos";
    static final String MENSAJE_FUERA_DE_MALAGA = "El origen y el destino deben estar en Málaga";

    private final JsonMapper jsonMapper;
    private final RutasProperties.LimiteMalaga limiteMalaga;

    public ValidadorPeticionRuta(JsonMapper jsonMapper, RutasProperties.LimiteMalaga limiteMalaga) {
        this.jsonMapper = jsonMapper;
        this.limiteMalaga = limiteMalaga;
    }

    /**
     * @param cuerpo el cuerpo de la petición tal como llegó; puede ser {@code null}
     * @return el origen y el destino, ya validados
     * @throws PeticionInvalidaException si no es un par de coordenadas válidas dentro de Málaga
     */
    public PeticionRuta validar(String cuerpo) {
        if (cuerpo == null || cuerpo.isBlank()) {
            throw new PeticionInvalidaException(MENSAJE_FORMATO);
        }
        JsonNode raiz;
        try {
            raiz = jsonMapper.readTree(cuerpo);
        } catch (JacksonException e) {
            // El mensaje de Jackson incluye un trozo del cuerpo: no se usa ni se registra (PP-4).
            throw new PeticionInvalidaException(MENSAJE_JSON_MAL_FORMADO);
        }
        if (raiz == null || !raiz.isObject()) {
            throw new PeticionInvalidaException(MENSAJE_FORMATO);
        }
        // PV-1: primero el formato de los dos puntos; PV-2: después, que estén en Málaga.
        Coordenada origen = coordenada(raiz.get("origen"));
        Coordenada destino = coordenada(raiz.get("destino"));
        if (!limiteMalaga.contiene(origen) || !limiteMalaga.contiene(destino)) {
            throw new PeticionInvalidaException(MENSAJE_FUERA_DE_MALAGA);
        }
        return new PeticionRuta(origen, destino);
    }

    private static Coordenada coordenada(JsonNode punto) {
        if (punto == null || !punto.isObject()) {
            throw new PeticionInvalidaException(MENSAJE_FORMATO);
        }
        return new Coordenada(numeroFinito(punto.get("lat")), numeroFinito(punto.get("lon")));
    }

    private static double numeroFinito(JsonNode valor) {
        // isNumber() es falso para null, texto, booleanos, objetos y listas.
        if (valor == null || !valor.isNumber()) {
            throw new PeticionInvalidaException(MENSAJE_FORMATO);
        }
        double numero = valor.asDouble();
        // Un número enorme (1e400) se lee como infinito.
        if (!Double.isFinite(numero)) {
            throw new PeticionInvalidaException(MENSAJE_FORMATO);
        }
        return numero;
    }
}

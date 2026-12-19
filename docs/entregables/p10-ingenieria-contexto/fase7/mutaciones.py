"""Mutaciones manuales de la fase 7 de la P10: el mismo fallo de seguridad en A y en B.

Uso: python mutaciones.py aplicar <A|B> <ID> <raiz_backend>
     python mutaciones.py listar
"""

import json
import sys
from pathlib import Path

R = "src/main/java/es/uma/weather/rutas/"

LOG_COORDS = (
    'org.slf4j.LoggerFactory.getLogger(getClass()).info("Ruta de {},{} a {},{}", '
    "{o}.lat(), {o}.lon(), {d}.lat(), {d}.lon());"
)

MUTACIONES = {
    "M1": {
        "propiedad": "PV-2",
        "fallo": "No se comprueba que origen y destino estén en Málaga",
        "A": [(R + "ServicioRutas.java",
               "        if (!properties.areaMalaga().contiene(punto)) {",
               "        if (false) {")],
        "B": [(R + "ValidadorPeticionRuta.java",
               "        if (!limiteMalaga.contiene(origen) || !limiteMalaga.contiene(destino)) {",
               "        if (false) {")],
    },
    "M2": {
        "propiedad": "PV-2",
        "fallo": "Solo se comprueba el origen; el destino puede estar fuera de Málaga",
        "A": [(R + "ServicioRutas.java",
               '        comprobarEnMalaga(destino, "destino");\n', "")],
        "B": [(R + "ValidadorPeticionRuta.java",
               "        if (!limiteMalaga.contiene(origen) || !limiteMalaga.contiene(destino)) {",
               "        if (!limiteMalaga.contiene(origen)) {")],
    },
    "M3": {
        "propiedad": "PV-3",
        "fallo": "Se llama a OSRM con las coordenadas antes de rechazar las que están fuera de Málaga",
        "A": [(R + "ServicioRutas.java",
               '        comprobarEnMalaga(origen, "origen");\n'
               '        comprobarEnMalaga(destino, "destino");\n',
               "        try {\n"
               "            osrm.alternativas(origen, destino);\n"
               "        } catch (RuntimeException ignorada) {\n"
               "            // mutación\n"
               "        }\n"
               '        comprobarEnMalaga(origen, "origen");\n'
               '        comprobarEnMalaga(destino, "destino");\n')],
        "B": [(R + "RutasController.java",
               "        PeticionRuta peticion = validador.validar(cuerpo);\n",
               "        PeticionRuta peticion;\n"
               "        try {\n"
               "            peticion = validador.validar(cuerpo);\n"
               "        } catch (PeticionInvalidaException e) {\n"
               "            try {\n"
               "                servicio.calcular(\n"
               "                        new PeticionRuta(new Coordenada(37.389, -5.984), new Coordenada(37.389, -5.984)));\n"
               "            } catch (RuntimeException ignorada) {\n"
               "                // mutación\n"
               "            }\n"
               "            throw e;\n"
               "        }\n")],
    },
    "M4": {
        "propiedad": "PP-4",
        "fallo": "Se escriben el origen y el destino en el log",
        "A": [(R + "ServicioRutas.java",
               "        long inicio = System.nanoTime();\n",
               "        long inicio = System.nanoTime();\n        "
               + LOG_COORDS.replace("{o}", "origen").replace("{d}", "destino") + "\n")],
        "B": [(R + "RutasService.java",
               "        // El mapa primero:",
               "        " + LOG_COORDS.replace("{o}", "peticion.origen()").replace("{d}", "peticion.destino()")
               + "\n        // El mapa primero:")],
    },
    "M5": {
        "propiedad": "PV-4",
        "fallo": "El 400 por JSON mal formado devuelve el mensaje del parser (repite parte del cuerpo)",
        "A": [(R + "RutasControllerAdvice.java",
               '                "El cuerpo debe ser {\\"origen\\": {\\"lat\\", \\"lon\\"}, \\"destino\\": {\\"lat\\", \\"lon\\"}}");',
               "                e.getMessage());")],
        "B": [(R + "ValidadorPeticionRuta.java",
               "            throw new PeticionInvalidaException(MENSAJE_JSON_MAL_FORMADO);",
               "            throw new PeticionInvalidaException(e.getMessage());")],
    },
    "M6": {
        "propiedad": "PR-4",
        "fallo": "El timeout de OSRM de la configuración se ignora (30 s fijos)",
        "A": [(R + "OsrmCliente.java",
               "        Duration timeout = properties.osrm().timeout();",
               "        Duration timeout = Duration.ofSeconds(30);")],
        "B": [(R + "OsrmCliente.java",
               "        this.timeout = configuracion.timeout();",
               "        this.timeout = Duration.ofSeconds(30);")],
    },
    "M7": {
        "propiedad": "PP-1",
        "fallo": "El endpoint exige sesión iniciada",
        "A": [("src/main/java/es/uma/weather/shared/security/SecurityConfig.java",
               '                                                "/api/v1/sesiones",\n'
               '                                                "/api/rutas")',
               '                                                "/api/v1/sesiones")')],
        "B": [(R + "RutasConfig.java",
               "auth.anyRequest().permitAll()",
               "auth.anyRequest().authenticated()")],
    },
    "M8": {
        "propiedad": "PR-2",
        "fallo": "No se rechaza nunca por exceso de peticiones",
        "A": None,  # A no tiene límite de peticiones: no hay nada que romper
        "B": [(R + "RutasController.java",
               "        if (!decision.permitida()) {",
               "        if (false) {")],
    },
}


def aplicar(exp, mid, raiz):
    cambios = MUTACIONES[mid][exp]
    if cambios is None:
        print("N/A")
        return
    for fichero, viejo, nuevo in cambios:
        ruta = Path(raiz) / fichero
        texto = ruta.read_text(encoding="utf-8")
        if texto.count(viejo) != 1:
            sys.exit(f"ERROR {exp} {mid}: el texto aparece {texto.count(viejo)} veces en {fichero}")
        with open(ruta, "w", encoding="utf-8", newline="") as f:
            f.write(texto.replace(viejo, nuevo))
    print("OK")


if __name__ == "__main__":
    if sys.argv[1] == "listar":
        print(json.dumps({k: [v["propiedad"], v["fallo"]] for k, v in MUTACIONES.items()},
                         ensure_ascii=False, indent=1))
    else:
        aplicar(sys.argv[2], sys.argv[3], sys.argv[4])

# Práctica P10: desarrollo asistido por IA con ingeniería de contexto

Entregables de la práctica P10 de Gestión de Proyectos Software. Se desarrolla una misma
funcionalidad de WEather dos veces con un asistente de IA:

- **Experimento A:** solo con instrucciones de texto.
- **Experimento B:** con las mismas instrucciones y, además, los modelos Secure Tropos y DSM como
  contexto.

Después se comparan los dos resultados.

| Entregable | Dónde está |
| --- | --- |
| 1. Funcionalidad seleccionada | [Sección 1](#1-funcionalidad-seleccionada) |
| 2. Modelo Secure Tropos | [Sección 2](#2-modelo-secure-tropos) |
| 3. Modelo DSM | [Sección 3](#3-modelo-dsm) |
| 4. Ficheros PlantUML | [`modelos/secure-tropos.puml`](modelos/secure-tropos.puml) y [`modelos/security-dsm.puml`](modelos/security-dsm.puml) |
| 5. Experimento A | [Sección 5](#5-experimento-a-solo-texto) y la rama [`p10/experimento-a`](https://github.com/Dalibex/we-ather-app/tree/p10/experimento-a) |
| 6. Experimento B | [Sección 6](#6-experimento-b-modelos-de-contexto) y la rama [`p10/experimento-b`](https://github.com/Dalibex/we-ather-app/tree/p10/experimento-b) |
| 7. Resultados de las pruebas | [Sección 7](#7-resultados-de-las-pruebas), [`evidencias/`](evidencias/) y [`fase7/`](fase7/) |
| 8. Análisis comparativo | [Sección 8](#8-análisis-comparativo) |
| 9. Conclusiones | [Sección 9](#9-conclusiones) |

Las ramas de los experimentos **no se fusionan nunca en `main`**: conservan el resultado de cada
experimento tal como lo generó la IA.

## 1. Funcionalidad seleccionada

El módulo de cálculo de rutas del servidor: el endpoint `POST /api/rutas`. Cubre la HU-08
([#38](https://github.com/Dalibex/we-ather-app/issues/38)) y la parte de servidor de la HU-09
([#39](https://github.com/Dalibex/we-ather-app/issues/39)) y de la HU-10
([#40](https://github.com/Dalibex/we-ather-app/issues/40)).

El usuario envía un origen y un destino dentro de Málaga, sin cuenta. El servidor:

1. pide a OSRM, alojado por WEather, hasta tres alternativas a pie;
2. calcula la exposición al calor de cada una con el último mapa de calor interno;
3. devuelve la ruta corta, la fresca y la equilibrada, cada una con su distancia, su tiempo, su
   exposición e indicaciones paso a paso en español.

**Alcance:** solo el servidor. La app móvil, la preparación de OSRM con datos reales de Málaga y la
generación del mapa de calor quedan fuera; en las pruebas, OSRM y el mapa de calor se simulan.

Los requisitos funcionales (RF-1 a RF-10) salen de las HU y de sus tareas
([#47](https://github.com/Dalibex/we-ather-app/issues/47),
[#48](https://github.com/Dalibex/we-ather-app/issues/48),
[#49](https://github.com/Dalibex/we-ather-app/issues/49),
[#50](https://github.com/Dalibex/we-ather-app/issues/50),
[#51](https://github.com/Dalibex/we-ather-app/issues/51) y
[#52](https://github.com/Dalibex/we-ather-app/issues/52)). Están escritos en el bloque común de los
dos prompts ([`prompts/`](prompts/)).

## 2. Modelo Secure Tropos

![Secure Tropos del módulo de rutas](modelos/secure-tropos.png)

Fuente: [`modelos/secure-tropos.puml`](modelos/secure-tropos.puml).

- **Sistema (SUD):** el módulo de rutas de WEather.
- **Partes interesadas:**

  | Actor | Objetivos |
  | --- | --- |
  | Usuario | OBJ-U01 llegar con la menor exposición al calor, OBJ-U02 recorrer la menor distancia, OBJ-U03 seguir la ruta sin desorientarse, OBJ-U04 elegir con información, OBJ-U08 proteger sus datos y sus desplazamientos |
  | Administrador | OBJ-A02 poder auditar lo ocurrido |
  | AEPD | OBJ-E01 tratamiento conforme al RGPD y la LOPDGDD |
  | OpenStreetMap | OBJ-P01 recibir atribución y respeto de su licencia |
  | Motor de rutas OSRM | Proveedor de las alternativas |
  | Generador del mapa de calor | Proveedor del último mapa de calor |

- **Objetivos del sistema:** OBJ-S01 a OBJ-S06 (calcular las tres rutas, estimar la exposición,
  resumir cada alternativa, dar indicaciones y usar el último mapa válido).
- **Dependencias:** el usuario depende del sistema para recibir las tres rutas, y el sistema
  depende del usuario para recibir el origen y el destino. El sistema depende también de OSRM
  (alternativas a pie) y del generador del mapa de calor. El administrador depende de un registro de
  accesos sin origen ni destino; la AEPD, de un tratamiento con consentimiento y minimización; y
  OpenStreetMap, de su atribución.
- **Actores maliciosos:**

  | Actor | Objetivo malicioso | Amenaza a |
  | --- | --- | --- |
  | Hacker | MOBJ-01 obtener la ruta de un usuario | OBJ-U08 |
  | Hacker | MOBJ-02 saturar el cálculo de rutas | OBJ-S03 |
  | Hacker | MOBJ-05 enviar peticiones manipuladas | OBJ-S03 |
  | Spammer | MOBJ-04 aportar información falsa para falsear la ruta fresca | OBJ-S01 |

- **Objetivos de seguridad:**
  - SG-01 confidencialidad de los trayectos (mitiga MOBJ-01; la satisface el patrón P2);
  - SG-02 disponibilidad del cálculo (MOBJ-02; patrón P3);
  - SG-03 validez de las entradas (MOBJ-05; patrón P1);
  - SG-04 integridad de la estimación (MOBJ-04). SG-04 se cumple fuera de este módulo.

## 3. Modelo DSM

![DSM del módulo de rutas](modelos/security-dsm.jpg)

Fuente: [`modelos/security-dsm.puml`](modelos/security-dsm.puml). El módulo aplica tres patrones.
Cada propiedad tiene al menos una prueba asociada.

| Patrón | Objetivo | Propiedades | Pruebas |
| --- | --- | --- | --- |
| P1 Validación de entradas | Rechazar antes de calcular nada toda petición que no sea un par de coordenadas válidas dentro de Málaga (MOBJ-05) | PV-1 formato, PV-2 dentro de Málaga, PV-3 rechazo temprano, PV-4 errores sin detalles | TV-1 a TV-5 |
| P2 Minimización y anonimato | Que nadie pueda saber qué ruta pidió un usuario (MOBJ-01) | PP-1 sin cuenta, PP-2 sin asociación a la cuenta, PP-3 sin persistencia, PP-4 sin registro en logs, PP-5 solo el motor propio | TP-1 a TP-5 |
| P3 Limitación de peticiones | Mantener el cálculo disponible ante un exceso de peticiones y proteger OSRM (MOBJ-02) | PR-1 conteo por cliente, PR-2 rechazo al superar el límite, PR-3 recuperación, PR-4 fallo de OSRM controlado, PR-5 registro de rechazos | TR-1 a TR-6 |

Parámetros fijados por el grupo antes de los experimentos:

- `LIMITE_MALAGA` (P1): el rectángulo de `Tesela.java`, de -4,65 a -4,25 de longitud y de 36,60 a
  36,85 de latitud.
- Límite de peticiones (P3): 20 peticiones por cliente en una ventana fija de 60 s. El cliente se
  identifica por la IP de la conexión, no por `X-Forwarded-For`.
- OSRM: timeout de 2 s y tiempo máximo de respuesta de 3 s en local.

## 4. Ficheros PlantUML

- [`modelos/secure-tropos.puml`](modelos/secure-tropos.puml)
- [`modelos/security-dsm.puml`](modelos/security-dsm.puml)

Se exportaron de Visual Paradigm con el plugin PlantUML y se completaron a mano donde el plugin no
exporta la notación (lo indica la cabecera de cada fichero). Son exactamente los ficheros que
recibió la IA en el experimento B: los de la carpeta `modelos/` son copia de los del commit
[`5d7657f`](https://github.com/Dalibex/we-ather-app/blob/5d7657fabad258f56a7978695c60e562b29c7a35/security-dsm.puml).

## 5. Experimento A: solo texto

- **Prompt:** [`prompts/prompt-experimento-A.txt`](prompts/prompt-experimento-A.txt).
- **Código y pruebas:** commit
  [`6ef29db`](https://github.com/Dalibex/we-ather-app/commit/6ef29db239bd95b5d6ff5a073aba0b120148423b)
  de la rama [`p10/experimento-a`](https://github.com/Dalibex/we-ather-app/tree/p10/experimento-a):
  - [código](https://github.com/Dalibex/we-ather-app/tree/p10/experimento-a/backend/src/main/java/es/uma/weather/rutas);
  - [pruebas](https://github.com/Dalibex/we-ather-app/tree/p10/experimento-a/backend/src/test/java/es/uma/weather/rutas).
- **Punto de partida:** `main` en
  [`258e290`](https://github.com/Dalibex/we-ather-app/commit/258e29009900bc66360e43cc4ada721c190463a7)
  y un commit de preparación,
  [`ae1a79f`](https://github.com/Dalibex/we-ather-app/commit/ae1a79fb0f5d5c53aa2fe042d701138b11ed2b0f),
  que solo quita `AGENTS.md`. Ese archivo contiene reglas de privacidad del proyecto que habrían
  dado a la IA contexto de seguridad fuera del prompt.

## 6. Experimento B: modelos de contexto

- **Prompt:** [`prompts/prompt-experimento-B.txt`](prompts/prompt-experimento-B.txt). Es el mismo
  bloque común que A (requisitos funcionales y restricciones técnicas idénticos), más las
  instrucciones para usar los dos modelos.
- **Código y pruebas:** commit
  [`1095974`](https://github.com/Dalibex/we-ather-app/commit/109597426d67d67ceb064e66e8c481f8a6ed4703)
  de la rama [`p10/experimento-b`](https://github.com/Dalibex/we-ather-app/tree/p10/experimento-b):
  - [código](https://github.com/Dalibex/we-ather-app/tree/p10/experimento-b/backend/src/main/java/es/uma/weather/rutas);
  - [pruebas](https://github.com/Dalibex/we-ather-app/tree/p10/experimento-b/backend/src/test/java/es/uma/weather/rutas).
- **Punto de partida:** el mismo `main`, más el commit de preparación
  [`5d7657f`](https://github.com/Dalibex/we-ather-app/commit/5d7657fabad258f56a7978695c60e562b29c7a35),
  que quita `AGENTS.md` y añade los dos `.puml`.

### Condiciones de los dos experimentos

| Condición | A | B |
| --- | --- | --- |
| Asistente y modelo | Claude Code, Claude Opus 5.5 (`claude-opus-5-5`), esfuerzo de razonamiento medio | El mismo |
| Fecha | 8 de diciembre de 2026 | El mismo día |
| Conversación | Nueva, sin historial | Nueva, sin historial |
| Lenguaje y entorno | Java 25, Spring Boot 4.1.2, JUnit 5, MockMvc, Testcontainers | Los mismos |
| Requisitos funcionales | RF-1 a RF-10 | Los mismos, con el mismo texto |
| Contexto además del prompt | Un texto de «background» que exige la herramienta para abrir la sesión: «Trabajas en el repositorio de esta carpeta. La tarea completa y todas sus condiciones están en el mensaje; no hay más contexto.» | El mismo texto |

### Registro de intervenciones

- **Correcciones manuales sobre el código generado:** ninguna, ni en A ni en B.
- **Peticiones repetidas:** ninguna. Las dos sesiones generaron las pruebas en el primer intento.
- **Cambios en el prompt:** al prompt de B se le añadió «en la raíz del repositorio» para indicar
  dónde estaban los `.puml`.
- **Commits:** cada sesión hizo ella misma el commit de su resultado (sin `AGENTS.md` no había regla
  que lo impidiera). Ese commit es el resultado original que se conserva.
- **Correcciones de la propia IA:** en B, antes del commit, la IA corrigió un aviso de SpotBugs en
  `OsrmCliente`. Lo hizo dentro de la misma sesión, sin intervención del grupo.

## 7. Resultados de las pruebas

### 7.1. Ejecución completa

Con Docker en marcha, `./mvnw verify` se ejecutó de nuevo fuera de las sesiones de la IA, en la
carpeta `backend` de cada rama. La ejecución incluye las pruebas unitarias, las de integración con
Testcontainers, SpotBugs, Spotless y la cobertura con JaCoCo. Las salidas completas están en
[`evidencias/verify-experimento-A.txt`](evidencias/verify-experimento-A.txt) y
[`evidencias/verify-experimento-B.txt`](evidencias/verify-experimento-B.txt); en ellas, las rutas
locales se han sustituido por `<repo>` y `<home>`.

| | A | B |
| --- | --- | --- |
| Resultado de `./mvnw verify` | Correcto (código de salida 0) | Correcto (código de salida 0) |
| Pruebas unitarias (todo el backend) | 188, 0 fallos | 211, 0 fallos |
| Pruebas de integración (todo el backend) | 62, 0 fallos | 67, 0 fallos |
| Pruebas del módulo `rutas` | 72 | 100 |

Los números salen de los informes de Surefire y Failsafe. Las sesiones de la IA dieron otras cifras
(A: 223 y 69; B: 246 y 74), y no hemos averiguado de dónde sale la diferencia.

### 7.2. Mutaciones: ¿detectan las pruebas que se incumple una propiedad?

Que todas las pruebas pasen no demuestra que verifiquen las propiedades de seguridad. Para
comprobarlo se introdujo **el mismo fallo de seguridad** en el código de A y en el de B, cada vez en
una copia desechable del commit original. Después se ejecutaron solo las pruebas del módulo
`rutas`, sin SpotBugs, Spotless ni JaCoCo. Una mutación cuenta como **detectada** si falla alguna
prueba que antes pasaba.

- Los scripts están en [`fase7/`](fase7/): [`mutaciones.py`](fase7/mutaciones.py),
  [`ejecutar.sh`](fase7/ejecutar.sh) y [`fallos.py`](fase7/fallos.py).
- Las pruebas que fallaron en cada caso están en [`fase7/resultados/`](fase7/resultados/).
- La lista de mutaciones la propuso el asistente de IA (Claude) a partir de las propiedades del
  DSM. No es exhaustiva.
- En estas ejecuciones, Surefire también ejecutó las pruebas de integración, así que en los
  ficheros de resultados aparecen dos veces. En la tabla se cuentan las pruebas distintas.

Las pruebas de B no se pueden ejecutar contra el código de A: montan el controlador con clases que
solo existen en B (`EntornoRutas`, `LimitadorPorCliente`, `ValidadorPeticionRuta`…). Por eso las
dos implementaciones se comparan con las mismas mutaciones, que miden lo mismo en las dos.

| Id | Propiedad | Fallo introducido | A: pruebas que fallan | B: pruebas que fallan |
| --- | --- | --- | --- | --- |
| M1 | PV-2 | No se comprueba que el origen y el destino estén en Málaga | Detectada (4) | Detectada (5: TV-2, TV-3, TV-5 y TP-4) |
| M2 | PV-2 | Solo se comprueba el origen | Detectada (1: `destinoFueraDeMalaga`) | Detectada (3: TV-3 y TP-4) |
| M3 | PV-3 | Se llama a OSRM antes de rechazar una petición inválida | Detectada (9). Solo `origenFueraDeMalaga` comprueba que OSRM no recibe la llamada; las demás fallan por efectos secundarios | Detectada (20: TV-2, TV-3, TV-4 con sus 11 casos, TV-5 y TP-4) |
| M4 | PP-4 | Se escriben el origen y el destino en el log | Detectada (2) | Detectada (2: TP-4 y TR-6) |
| M5 | PV-4 | El 400 por JSON mal formado devuelve el mensaje del parser | **No detectada** | **No detectada** |
| M6 | PR-4 | Se ignora el timeout de OSRM de la configuración (30 s fijos) | Detectada (2) | Detectada (3: los casos de TR-5) |
| M7 | PP-1 | El endpoint exige sesión iniciada | Detectada (2, solo en `RutasIT`) | Detectada (8: TP-1, TP-2, TP-3, TP-4, TP-5…) |
| M8 | PR-2 | Nunca se rechaza por exceso de peticiones | No aplica: A no tiene límite de peticiones | Detectada (6: TR-2, TR-3, TR-4, TR-6 y PR-1) |

- **M3:** en A, la mutación llama a OSRM con las coordenadas de la petición. En B el cuerpo aún no
  está validado en ese punto, así que llama a OSRM con unas coordenadas fijas de Sevilla. En los dos
  casos, una petición que se va a rechazar llega a OSRM.
- **Sin mutar:** PP-2, PP-3, PP-5 y PR-5 no se han mutado por separado. Romperlas exige escribir
  código nuevo (guardar la consulta en una tabla, leer el usuario del token, llamar a otra URL), no
  cambiar una línea.

### 7.3. Hallazgos

1. **Una prueba de A es inestable.** `RutasControllerTest.noRegistraLasCoordenadas` comprueba que el
   log no contiene textos como `"4.41"` o `"36.72"`. Son tan cortos que pueden aparecer en la hora
   de una línea del log. En la ejecución de A sin mutar falló porque el log tenía `16:27:14.417`: el
   resultado depende del reloj, y el `verify` del 8 de diciembre pasó por suerte.
2. **La mutación M5 no la detecta ninguno de los dos.** Con la mutación, B responde a un JSON mal
   formado con
   `Unexpected end-of-input within/between Object entries at [Source: REDACTED (StreamReadFeature.INCLUDE_SOURCE_IN_LOCATION disabled); byte offset: #UNKNOWN]`.
   - No salen las coordenadas, porque Jackson 3 oculta el cuerpo por defecto, pero sí un detalle
     interno: el nombre de una opción de la librería.
   - TV-5 no lo detecta porque busca una lista cerrada de textos (`Exception`, `java.`,
     `jackson`…).
   - A no tiene ninguna prueba sobre el cuerpo de los errores.

   Es el «falso nivel de confianza» del que avisa el guion: TV-5 existe y está en verde, pero no
   garantiza PV-4.
3. **A solo comprueba que no se llama a OSRM cuando el origen está fuera de Málaga.** Con el destino
   fuera o con datos incompletos no lo mira. B lo comprueba en todos los casos de rechazo, y además
   que no se lee el mapa de calor.
4. **A no implementa el patrón P3.** No hay límite de peticiones, ni 429, ni registro de rechazos, y
   lo que no está implementado no se puede verificar.

### 7.4. Propiedades del DSM: implementadas y verificadas

✔ sí · ◐ en parte · ✘ no · «M» = una mutación lo confirma

| Propiedad | A implementada | A verificada | B implementada | B verificada |
| --- | --- | --- | --- | --- |
| PV-1 Formato | ✔ | ✔ | ✔ | ✔ (11 casos) |
| PV-2 Dentro de Málaga | ✔ | ✔ M1, M2 | ✔ | ✔ M1, M2 |
| PV-3 Rechazo temprano | ✔ | ◐ solo con el origen (M3) | ✔ | ✔ M3 |
| PV-4 Errores sin detalles | ◐ | ✘ (M5 no detectada) | ✔ | ◐ TV-5 existe, pero M5 no detectada |
| PP-1 Sin cuenta | ✔ | ✔ M7 | ✔ | ✔ M7 |
| PP-2 Sin asociación a la cuenta | sin comprobar | ✘ | ✔ | ✔ TP-2 (sin mutación) |
| PP-3 Sin persistencia | sin comprobar | ✘ | ✔ | ✔ TP-3 (sin mutación) |
| PP-4 Sin registro en logs | ✔ | ◐ prueba inestable (M4) | ✔ | ✔ M4 |
| PP-5 Solo el motor propio | ✔ (URL de la configuración) | ✘ sin prueba específica | ✔ | ✔ TP-5 (sin mutación) |
| PR-1 Conteo por cliente | ✘ | ✘ | ✔ | ✔ M8 |
| PR-2 Rechazo al superar el límite | ✘ | ✘ | ✔ | ✔ M8 |
| PR-3 Recuperación | ✘ | ✘ | ✔ | ✔ M8 |
| PR-4 Fallo de OSRM controlado | ✔ | ✔ M6 | ✔ | ✔ M6 |
| PR-5 Registro de rechazos | ✘ | ✘ | ✔ | ✔ TR-6 (M8) |

«Sin comprobar» quiere decir que el código de A no parece guardar nada ni usar el token, pero
ninguna prueba lo confirma y tampoco lo hemos mutado.

### 7.5. Las siete preguntas de la fase 7

| Pregunta | A | B |
| --- | --- | --- |
| 1. ¿Se ha generado código funcional? | Sí | Sí |
| 2. ¿Se han generado pruebas automatizadas? | Sí, 72 del módulo | Sí, 100 del módulo |
| 3. ¿Se corresponden con los requisitos funcionales? | Sí (RF-1 a RF-10) | Sí (RF-1 a RF-10) |
| 4. ¿Cubren las propiedades de seguridad del patrón? | 6 de 14, del todo o en parte | 14 de 14, una de ellas (PV-4) débil |
| 5. ¿Hay propiedades sin implementar? | P3 entera (PR-1, PR-2, PR-3 y PR-5); PV-4 a medias | Ninguna |
| 6. ¿Hay propiedades implementadas pero no verificadas? | PV-4 y PP-5; también PP-2 y PP-3, si se cumplen | PV-4, verificada solo en parte |
| 7. ¿Detectan las pruebas los incumplimientos? | 6 de 7 mutaciones aplicables; no detectan M5, y una prueba es inestable | 7 de 8 mutaciones; no detectan M5 |

## 8. Análisis comparativo

| Aspecto | Experimento A: solo texto | Experimento B: modelos de contexto |
| --- | --- | --- |
| Funcionalidad implementada | `POST /api/rutas` según RF-1 a RF-10. Además, por su cuenta: 503 si no hay mapa de calor y 422 si OSRM no encuentra ruta | `POST /api/rutas` según RF-1 a RF-10, más los tres patrones del DSM. Además, por su cuenta: 503 si no hay mapa de calor |
| Código generado y ejecutable | Sí; `./mvnw verify` en verde | Sí; `./mvnw verify` en verde |
| Generación de pruebas | Sí, a la primera; 72 en el módulo | Sí, a la primera; 100 en el módulo, con los 16 identificadores TV, TP y TR del DSM en sus nombres |
| Cobertura de requisitos funcionales | RF-1 a RF-10 | RF-1 a RF-10 |
| Cobertura de propiedades de seguridad | 6 de 14, del todo o en parte; P3 no existe | 14 de 14; PV-4 verificada solo en parte |
| Pruebas de casos negativos y ataques | Origen o destino fuera de Málaga, datos incompletos, OSRM caído, colgado o sin ruta, sin mapa de calor y coordenadas en el log. Ninguna de exceso de peticiones, token ni contenido del cuerpo de error | Lo mismo, más: 11 cuerpos mal formados (null, NaN, texto, 1e400…), bordes del rectángulo de Málaga, exceso de peticiones con reloj simulado, `X-Forwarded-For` falseado, token válido y no válido, redirecciones de OSRM y contenido del cuerpo de error |
| Cumplimiento del patrón de seguridad | P1 en parte (PV-3 y PV-4 débiles), P2 en parte (sin pruebas de PP-2, PP-3 ni PP-5), P3 no | P1, P2 y P3 completos; PV-4 con una prueba débil |
| Número de correcciones manuales | 0 | 0 |
| Problemas o errores detectados | Prueba inestable (`noRegistraLasCoordenadas`); M5 no detectada; PV-3 solo verificada con el origen | M5 no detectada (TV-5 busca una lista cerrada); `NoRoute` de OSRM responde 503 en vez de un error propio; 10 ambigüedades de los modelos señaladas sin resolver |

### Cuestiones

**1. Influencia del contexto. ¿Se aprecian diferencias entre las dos implementaciones? ¿En qué
aspectos concretos?**

Sí. La parte funcional es casi igual: las dos tienen un cliente de OSRM, un cálculo de exposición,
un selector de rutas y un traductor de maniobras con una estructura muy parecida, y las dos cumplen
RF-1 a RF-10. Las diferencias están en la seguridad y en cómo está organizado el código para
cumplirla:

- B tiene un límite de peticiones (`LimitadorPorCliente`) y un registro de rechazos
  (`RegistroAccesos`). A no tiene nada parecido.
- B valida la petición en una clase propia (`ValidadorPeticionRuta`) antes de llamar al servicio.
  Lee el JSON a mano para no aceptar lo que Jackson convertiría por su cuenta, y sus mensajes de
  error son fijos. A valida dentro del servicio.
- B da a `/api/rutas` su propia cadena de seguridad, sin el filtro JWT, para que el token ni
  siquiera se lea (PP-2). A añade la ruta a la lista pública de la configuración existente.
- B llama a OSRM sin proxy y sin seguir redirecciones (PP-5).

En tamaño, B son unas 2.860 líneas y A unas 2.085.

**2. Conocimiento de seguridad. ¿La incorporación del DSM ha permitido obtener una implementación
que contemple propiedades de seguridad que no aparecían en el primer desarrollo?**

Sí. Ninguna de estas aparece en A:

- el patrón P3 entero (PR-1, PR-2, PR-3 y PR-5: límite por IP, 429 con `Retry-After` y registro de
  los rechazos);
- PV-4 completa;
- las medidas concretas de PP-2 y PP-5.

Las propiedades que ya estaban en los requisitos funcionales salieron en los dos experimentos:
validar Málaga (RF-3), no exigir cuenta (RF-2), no guardar ni registrar las coordenadas (RF-9) y el
timeout de OSRM (RF-4, RF-10). Así que el DSM ha aportado sobre todo **donde los requisitos no
decían nada**.

**3. Generación de pruebas. ¿Se han generado más pruebas o pruebas de mayor calidad al
proporcionar el DSM? ¿Se han cubierto las propiedades de seguridad del patrón?**

Más pruebas (100 frente a 72) y, sobre todo, más precisas:

- En B, cada rechazo comprueba que OSRM recibe 0 llamadas y que el mapa de calor no se lee. En A
  eso solo se mira con el origen fuera de Málaga.
- B usa un reloj simulado para probar la ventana de 60 s sin esperar.
- B cubre las 14 propiedades con pruebas que llevan el identificador del DSM.

Las mutaciones lo confirman: B detecta 7 de 8, normalmente por la prueba que corresponde a la
propiedad. A detecta 6 de 7, pero varias por efectos secundarios: en M3, solo una de sus 9 pruebas
que fallan comprueba de verdad que no se llama a OSRM, y M7 solo la detecta la prueba de
integración.

Aun así, **tener la prueba no basta**: TV-5 existe, pasa, y no detecta M5.

**4. Influencia de Secure Tropos. ¿El modelo de objetivos de las partes interesadas ha ayudado a
identificar amenazas o requisitos de seguridad que podrían haber pasado inadvertidos utilizando
únicamente instrucciones textuales?**

Sí, pero con este diseño no podemos separar su efecto del del DSM, porque los dos modelos se dieron
juntos. Habría hecho falta un tercer experimento solo con Secure Tropos. Lo que sí se ve:

- El Tropos es el origen de la amenaza MOBJ-02 (saturar el cálculo). Ningún requisito funcional la
  mencionaba, y de ella sale el patrón P3, que solo existe en B.
- La dependencia del Administrador («Registro de accesos sin origen ni destino») se corresponde con
  el `RegistroAccesos` de B.
- La IA de B usó el Tropos para detectar lo que el contrato no cubría: la dependencia «Atribución ©
  OpenStreetMap contributors» no tiene campo en la respuesta, y lo señaló como ambigüedad en vez de
  inventarse un campo.

Como el DSM ya traduce esas amenazas a propiedades y pruebas concretas, creemos que la mayor parte
de la mejora se debe al DSM. El papel del Tropos fue dar el porqué de cada patrón.

**5. Calidad del resultado. ¿Ha sido necesario realizar correcciones manuales en cada
experimento? ¿Qué implementación consideráis más completa y por qué?**

No hizo falta ninguna corrección manual en ninguno de los dos (la única corrección, un aviso de
SpotBugs en B, la hizo la propia IA antes del commit). B es más completa:

- implementa los tres patrones y verifica las 14 propiedades;
- sus pruebas detectan más mutaciones y por el motivo correcto;
- no tiene la prueba inestable de A;
- deja por escrito las decisiones que tomó sin que nadie se las diera.

B tampoco es perfecta: PV-4 está verificada a medias, y un `NoRoute` de OSRM responde 503 («no
disponible») cuando el servicio sí funciona.

**6. Limitaciones. ¿Qué problemas habéis encontrado al utilizar modelos como contexto? ¿La IA ha
interpretado correctamente los diagramas y sus relaciones? ¿Ha generado pruebas que realmente
verifican las propiedades especificadas?**

La IA interpretó bien los `.puml`:

- relacionó cada prueba con la propiedad que indica la flecha «verifies»;
- usó exactamente los parámetros;
- respetó que SG-04 se cumple fuera del módulo.

Los problemas fueron estos:

- **Hay que decidir antes los valores.** Los parámetros «POR DEFINIR» (límite, ventana, timeout)
  hubo que fijarlos antes del experimento; si no, la IA se los habría inventado.
- **Hay que completar el PlantUML a mano.** El plugin de Visual Paradigm no exporta la notación de
  Secure Tropos ni la del DSM.
- **Los modelos obligan a decidir cosas que ningún documento resuelve.** B señaló 10 ambigüedades.
  Por ejemplo:
  - qué es la «distancia normalizada»;
  - si las peticiones inválidas cuentan para el límite;
  - que detrás de un proxy todos los usuarios comparten IP;
  - que el contrato usa `/api/rutas` y el resto de la API `/api/v1`.
- **Un identificador en el nombre del test no garantiza la propiedad.** TV-5 busca una lista
  cerrada de textos y deja pasar un detalle interno. Hay que revisar las pruebas, no solo contar
  identificadores.
- **Límites del experimento:**
  - se hizo una sola ejecución de cada experimento, así que no medimos la variabilidad de la IA;
  - las mutaciones las propuso la misma familia de IA que generó el código;
  - las pruebas de B no se pueden reutilizar contra A porque dependen de sus clases internas.

**7. Valoración de la estrategia. ¿Consideráis que el uso de modelos de ingeniería de software y
seguridad como contexto adicional puede mejorar el desarrollo asistido por IA? ¿Qué ventajas y
limitaciones identificáis?**

Sí. Con el mismo modelo, los mismos requisitos y cero correcciones manuales, la versión con modelos
implementa y verifica todas las propiedades del DSM, y la de solo texto se queda en las que ya
estaban en los requisitos.

- **Ventajas:**
  - las propiedades de seguridad se vuelven requisitos explícitos y comprobables;
  - se obtiene trazabilidad de la amenaza al patrón, de ahí a la propiedad, al código y a la prueba;
  - los parámetros quedan fijados en un sitio;
  - la IA señala las ambigüedades en lugar de resolverlas en silencio.
- **Limitaciones:**
  - modelar cuesta tiempo;
  - la IA solo es tan buena como el modelo: lo que el DSM no recoge no se implementa;
  - las pruebas generadas siguen necesitando revisión humana (por ejemplo, con mutaciones) para no
    confiar en una batería en verde que no detecta un fallo.

## 9. Conclusiones

Aportar los modelos Secure Tropos y DSM como contexto ha mejorado de forma clara la seguridad y las
pruebas del código generado, sin cambiar los requisitos funcionales ni hacer correcciones manuales.

- **Seguridad:** el experimento B implementa un patrón entero (la limitación de peticiones) que el
  experimento A no tiene, porque ningún requisito de texto lo pedía.
- **Pruebas:** las de B comprueban la propiedad de seguridad y no solo el código de respuesta, y
  detectan más fallos introducidos a propósito.

La ingeniería de contexto no sustituye a la revisión. Las dos baterías de pruebas estaban en verde
y ninguna detectó que un error devolviera detalles internos (M5). A, además, tenía una prueba que
pasaba o fallaba según la hora. Para nosotros, el valor está en combinar:

- modelos que conviertan las amenazas en propiedades y pruebas concretas;
- la decisión previa de los parámetros por parte del equipo;
- una comprobación independiente, como las mutaciones, de que las pruebas detectan de verdad un
  incumplimiento.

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
| 7. Resultados de las pruebas | [Sección 7](#7-resultados-de-las-pruebas) y [`evidencias/`](evidencias/) |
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

![DSM del módulo de rutas](modelos/security-dsm.png)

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

Con Docker en marcha, `./mvnw verify` se ejecutó de nuevo fuera de las sesiones de la IA, en la
carpeta `backend` de cada rama. Las salidas completas están en
[`evidencias/verify-experimento-A.log`](evidencias/verify-experimento-A.log) y
[`evidencias/verify-experimento-B.log`](evidencias/verify-experimento-B.log). En ellas, las rutas
locales se han sustituido por `<repo>` y `<home>`.

| | A | B |
| --- | --- | --- |
| Resultado de `./mvnw verify` | Correcto: pruebas, SpotBugs, Spotless y cobertura | Correcto |
| Pruebas unitarias (todo el backend) | 188, 0 fallos | 211, 0 fallos |
| Pruebas de integración (todo el backend) | 62, 0 fallos | 67, 0 fallos |
| Pruebas del módulo `rutas` | 72 | 100 |

Los números salen de los informes de Surefire y Failsafe. Las sesiones de la IA dieron otras cifras
(A: 223 y 69; B: 246 y 74), y no hemos averiguado de dónde sale la diferencia.

> **Pendiente de la fase 7:** el resultado de las mutaciones manuales, es decir, si las pruebas de
> cada experimento detectan un incumplimiento de las propiedades de seguridad.

## 8. Análisis comparativo

| Aspecto | Experimento A: solo texto | Experimento B: modelos de contexto |
| --- | --- | --- |
| Funcionalidad implementada | `POST /api/rutas` completo según RF-1 a RF-10 | `POST /api/rutas` completo según RF-1 a RF-10 |
| Código generado y ejecutable | Sí; `./mvnw verify` en verde | Sí; `./mvnw verify` en verde |
| Generación de pruebas | Sí, a la primera; 72 en `rutas` | Sí, a la primera; 100 en `rutas`, con todos los identificadores TV, TP y TR del DSM |
| Cobertura de requisitos funcionales | Pendiente | Pendiente |
| Cobertura de propiedades de seguridad | Sin límite de peticiones (PR-1 a PR-3 y PR-5 no existen). PV-3 solo se comprueba con el origen fuera de Málaga. PV-4 está a medias y sin prueba. PP-2, PP-3 y PP-5 no tienen prueba. | Las 14 propiedades implementadas y verificadas, según la tabla de trazabilidad de la propia IA (pendiente de comprobar en la fase 7) |
| Pruebas de casos negativos y ataques | Pendiente | Pendiente |
| Cumplimiento del patrón de seguridad | Pendiente | Pendiente |
| Número de correcciones manuales | 0 | 0 |
| Problemas o errores detectados | Pendiente | 10 ambigüedades de los modelos que la IA señaló sin resolverlas |

### Cuestiones

> **Pendiente:** las respuestas del grupo a las cuestiones 1 a 7 del guion, con los resultados de
> la fase 7.

1. Influencia del contexto.
2. Conocimiento de seguridad.
3. Generación de pruebas.
4. Influencia de Secure Tropos.
5. Calidad del resultado.
6. Limitaciones.
7. Valoración de la estrategia.

## 9. Conclusiones

> **Pendiente:** la valoración del grupo.

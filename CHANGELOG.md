# Changelog

Los cambios relevantes del proyecto se documentan en este archivo.

El formato sigue [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/) y el proyecto usa
[Versionado Semántico](https://semver.org/lang/es/).

## [Unreleased]

### Seguridad

- Overrides de pnpm en `frontend/pnpm-workspace.yaml` que suben dependencias transitivas de las
  herramientas de desarrollo a versiones sin vulnerabilidades conocidas: `ws` a partir de 7.5.14 y
  8.23.0, `glob` a partir de 14.0.6, `minimatch` a partir de 11.0.8 y `test-exclude` 7, que deja de
  usar glob 7. Cierran las 7 alertas de Dependabot abiertas.

### Añadido

- Asistente IA de prevención del calor: endpoint protegido `POST /api/ai/heat-advice`, validación de
  mediciones, integración con proveedor OpenAI-compatible y acceso desde el mapa móvil para usuarios
  autenticados. Las mediciones se obtienen del mapa de calor del servidor; la app no inventa valores.
  El modelo por defecto es `deepseek-chat` con el razonamiento desactivado, y el error por respuesta
  vacía indica el `finish_reason` del proveedor.
- Pruebas unitarias del servicio IA con proveedor HTTP simulado, pruebas del contrato y validación del
  controlador, y prueba móvil de envío del JWT y las mediciones.
- Documentación de la Práctica 11 en `docs/entregables/p11-ia-integracion/`, con prompts inicial
  y mejorado, entradas reproducibles, el script `comparar-prompts.ps1` y la comparación de los dos
  prompts con el proveedor real, con sus respuestas en JSON.
- Variables de configuración JWT y DeepSeek añadidas a `backend/.env.example`; la clave IA es opcional
  para arrancar localmente y el endpoint informa HTTP 503 si no está configurada.
- Base del repositorio: README, guía de contribución, código de conducta, política de seguridad,
  instrucciones para agentes (`AGENTS.md`), plantillas de issue y pull request, y configuración
  común (`.gitignore`, `.gitattributes`, `.editorconfig`).
- Integración continua: comprobación del título de las pull requests y jobs `lint`, `test`,
  `frontend` y `build`, que se saltan sus pasos mientras no exista su parte del proyecto.
- Dependabot: una PR semanal con las actualizaciones de las GitHub Actions.
- Entregables de la asignatura en `docs/entregables/`, una carpeta por práctica y un índice: ConOps
  y diagrama Tropos (P1), gestión de las prácticas 3 a 6, plan Open Source (P9), ingeniería de
  contexto (P10), integración de IA (P11) y dónde están las grabaciones de los dailies. El ConOps y
  la Práctica 3-6 están en Markdown. Se enlazan desde el README, la guía de contribución y
  `AGENTS.md`.
- Guía de contribución con los roles, los eventos Scrum, los acuerdos del equipo, la relación entre
  ClickUp y GitHub y la estrategia de pruebas.
- Esqueleto del proyecto: servidor Spring Boot con PostgreSQL, PostGIS y Flyway en `backend/`, app
  móvil (Expo) y panel de administración (Vite y React) en `frontend/`, y hook `pre-commit` que
  formatea el código. El arranque está en `docs/development.md`.
- Dependabot vigila también las dependencias de Maven y de pnpm.
- App móvil: la pantalla principal muestra el mapa base de Málaga con teselas de OpenStreetMap y su
  atribución (T-05.2). La app móvil tiene ya pruebas con Jest.
- Servidor: `GET /api/v1/teselas/{z}/{x}/{y}.png`, público, sirve las teselas de OpenStreetMap que
  cubren Málaga. Las descarga identificándose, las guarda en disco y, si OpenStreetMap falla, sirve
  la última copia válida. La app móvil pide las teselas al servidor (`EXPO_PUBLIC_API_URL`), porque
  OpenStreetMap bloquea las peticiones directas desde Android (T-05.2).
- App móvil: la atribución de OpenStreetMap y el logo del mapa se colocan por encima de los botones
  de navegación del sistema, para que se lean y se puedan pulsar (T-05.2).
- App móvil: guarda localmente las teselas; al volver a solicitar una que tenga más de siete días,
  la muestra mientras intenta actualizarla. Errores HTTP no pisan teselas válidas y Android limita
  los reintentos automáticos de fallos de red (T-05.4).
- App móvil: el mapa se limita a Málaga. No se puede alejar más allá de lo que ocupa la ciudad y,
  si se arrastra fuera, vuelve al borde de Málaga al soltarlo (T-05.3).
- App móvil: el mapa muestra la atribución de todos los proveedores de datos (OpenStreetMap,
  Open-Meteo, AEMET y Ayuntamiento de Málaga), cada una enlazada a su licencia o a su web
  (T-20.2).
- Servidor: límite de peticiones por proveedor de datos externo, configurado en
  `weather.proveedores.limites` de `application.yaml` (T-20.2).
- Servidor: ingesta manual de los datos del mapa de calor. `POST /api/ingestion/weather` guarda el
  tiempo de cinco puntos de Málaga (Open-Meteo) y `POST /api/ingestion/urban` guarda las calles
  (OpenStreetMap, Overpass), las dos con autenticación. `GET /api/heatmap` devuelve la última
  observación de cada punto. Fuentes y frecuencias en `docs/fuentes-datos.md` (T-17.1).
- Servidor: la ingesta meteorológica guarda también la nubosidad (`cloud_cover`) de cada punto.
  Las peticiones a Open-Meteo y Overpass se identifican con el `User-Agent` de WEather y tienen un
  tiempo máximo de espera (`spring.http.clients` en `application.yaml`), para que un proveedor que
  no responde no deje la ingesta colgada (T-17.2).
- Servidor: mapa de calor interno por zona en la tabla `zone_heat`. Se genera cada hora con la
  última observación de Open-Meteo de cada punto, ajustada con los reportes validados (todavía no
  hay ninguno). Las calles de Overpass se recargan cada semana, y al arrancar si faltan o tienen más
  de siete días. Las frecuencias se configuran en `weather.heat.schedule` (T-17.3, T-17.4).
- Servidor: el motor de rutas lee el mapa de calor interno con `HeatmapReader`, que devuelve el
  último mapa generado (zonas, cuándo se generó y de cuándo es su dato meteorológico más antiguo) y
  el calor de cualquier punto de Málaga, que es el de su zona más cercana. Si todavía no hay mapa,
  no devuelve ninguno (T-17.5).
- Servidor: el tiempo de Open-Meteo se refresca solo cada hora en punto (`weather.heat.refresco-cron`
  en `application.yaml`). Si Open-Meteo falla, `GET /api/heatmap` sigue devolviendo la última
  observación válida de cada punto (T-20.1).
- Servidor: registro de usuarios con `POST /api/v1/usuarios`, público. Guarda el correo normalizado y
  la contraseña cifrada con BCrypt, y responde `201`. Valida lo mismo que la app (correo con formato
  válido y de hasta 254 caracteres, contraseña de al menos 8 y la casilla de privacidad marcada), y
  además rechaza las contraseñas de más de 72 bytes, el máximo que admite BCrypt: si
  algo falla responde `400` y, si el correo ya tiene cuenta, `409`, los dos con un cuerpo
  `{codigo, mensaje}`. Las rutas protegidas
  piden un token JWT (`Authorization: Bearer`) firmado con la clave de `JWT_SECRET`, que sustituye a
  la autenticación HTTP Basic; el inicio de sesión que entrega el token llega con la T-02.3 (T-01.2).
- Servidor: inicio de sesión con `POST /api/v1/sesiones`, público. Recibe `{correo, contrasena}` y,
  si coinciden con una cuenta, responde `200` con `{token, tipo: "Bearer"}`. Si no coinciden,
  responde `401` con el mismo mensaje genérico exista o no el correo, y si falta un dato, `400`. El
  token lleva como sujeto el id del usuario y no su correo, porque cualquiera que lo tenga puede leer
  su contenido; los tokens anteriores, con el correo, dejan de valer (HU-02, T-02.3).
- App móvil: la app abre en una pantalla de bienvenida con «Iniciar sesión», «Crear cuenta» y
  «Continuar sin cuenta», que lleva al mapa. Desde el mapa, un botón pequeño abre el inicio de sesión
  (T-01.1).
- App móvil: pantalla de registro con correo, contraseña y la confirmación de tener 14 años o más y
  haber leído la política de privacidad, con un enlace para leerla. Todavía no valida ni envía los
  datos (HU-01, T-01.1).
- App móvil: el registro valida el formulario al pulsar «Crear cuenta»: un correo con formato
  correcto, una contraseña de al menos 8 caracteres y de no más de 72 bytes (el máximo que admite el
  servidor, T-01.2) y la casilla de edad y política marcada. Los
  errores aparecen bajo cada campo, el lector de pantalla los anuncia y desaparecen al corregir el
  campo. Si el correo ya está registrado lo dirá el servidor (HU-01, T-01.3).
- App móvil: pantalla de inicio de sesión con correo y contraseña. Todavía no autentica ni envía las
  credenciales al servidor (HU-02, T-02.1).
- App móvil: el registro envía la cuenta al servidor (`POST /api/v1/usuarios`). Si se crea, lleva al
  inicio de sesión con el correo escrito y el aviso «Cuenta creada. Ya puedes iniciar sesión.»; si el
  correo ya tiene cuenta, lo dice en el propio registro (HU-02, T-02.3).
- App móvil: el inicio de sesión se conecta con el servidor. Con credenciales correctas guarda el
  token en el almacén cifrado del móvil (`expo-secure-store`) y lleva al mapa; si no, muestra «Correo o
  contraseña incorrectos» o un aviso si no hay conexión. Al abrir la app, una sesión guardada y sin
  caducar lleva directamente al mapa. En el mapa, «Iniciar sesión» pasa a ser «Cerrar sesión», que
  borra el token (HU-02, T-02.3).
- App móvil: el registro y el inicio de sesión se enlazan entre sí y conservan el correo escrito al
  pasar de una a otra; el botón o gesto «atrás» de Android vuelve a la pantalla anterior; el
  formulario se desplaza si no cabe y se aparta del teclado.
- Política de privacidad en `docs/privacidad.md`: datos que se tratan, seudonimización de los
  reportes, servicios externos (OpenStreetMap no recibe la IP del usuario, porque el servidor sirve
  las teselas), plazos de conservación y bloqueo, derechos y edad mínima.
- Atribuciones de los recursos de terceros en `docs/atribuciones.md`.

### Cambiado

- Preparación para contribuciones de fuera del equipo (P9). La guía de contribución separa lo que
  vale para cualquier persona (informar de un error, proponer una funcionalidad y enviar un cambio
  desde un fork) del flujo del equipo. Las plantillas de issue pasan a formulario y se añade la de
  propuestas. La plantilla de pull request incluye las comprobaciones de los clientes. El código de
  conducta nombra a tres responsables para las denuncias. El README recoge las limitaciones de la
  versión 1.0, el arranque con las variables de `.env` y por dónde empezar a contribuir.

# Desarrollo local

Cómo arrancar WEather en tu máquina y qué comprobar antes de abrir una pull request. Los mismos
comandos son los que ejecuta la integración continua (`.github/workflows/ci.yml`).

## Requisitos

| Herramienta | Versión | Para qué |
| --- | --- | --- |
| JDK | 25 | Servidor (`backend/`). Maven no hace falta: se usa el wrapper `./mvnw` |
| Docker | Docker Desktop o Docker Engine con Compose | Base de datos local y pruebas de integración (Testcontainers) |
| Node.js | 24 (está en `frontend/.nvmrc`) | Clientes (`frontend/`) |
| pnpm | La que fija `packageManager` en `frontend/package.json` | Clientes. Con `corepack enable` se usa esa versión automáticamente |
| Git | Con `sh` disponible (Git for Windows lo trae) | El hook `pre-commit` |

## Estructura

| Carpeta | Contenido |
| --- | --- |
| `backend/` | Servidor: Spring Boot, PostgreSQL con PostGIS y migraciones Flyway |
| `frontend/apps/mobile/` | App móvil (Expo y React Native) |
| `frontend/apps/web/` | Panel de administración (Vite y React) |
| `.githooks/` | Hook `pre-commit` que formatea los archivos del commit |

## Servidor

```bash
cd backend
cp .env.example .env   # y cambia la contraseña; .env nunca se versiona
./mvnw spring-boot:run
```

Al arrancar, Spring Boot levanta el contenedor de PostgreSQL definido en `docker-compose.yaml` con
los valores de `.env` y aplica las migraciones de `src/main/resources/db/migration`. El estado del
servidor está en <http://localhost:8080/actuator/health>. Son públicos el health check, las teselas
del mapa (`/api/v1/teselas/{z}/{x}/{y}.png`), el registro (`POST /api/v1/usuarios`) y el inicio de
sesión (`POST /api/v1/sesiones`, que devuelve el token); el resto de rutas pide un token JWT en la
cabecera `Authorization: Bearer <token>`.

El servidor firma esos tokens con la clave de la variable de entorno `JWT_SECRET` y no arranca sin
ella. Tiene que ser una cadena Base64 de al menos 32 bytes, por ejemplo la que da
`openssl rand -base64 32`. Cada entorno usa su propia clave, que nunca se versiona. Las pruebas usan
una clave fija de prueba (`src/test/resources/config/application.yaml`).

El archivo `.env` lo lee Docker Compose para PostgreSQL, pero Spring Boot no lo carga por sí solo.
Para que las variables JWT y del proveedor IA lleguen al proceso Java, expórtalas antes de arrancar.
En PowerShell, desde `backend/`:

```powershell
Get-Content .env | ForEach-Object {
    if ($_ -match '^([^#][^=]*)=(.*)$') {
        [Environment]::SetEnvironmentVariable($matches[1].Trim(), $matches[2].Trim(), 'Process')
    }
}
.\mvnw spring-boot:run
```

En Bash, desde `backend/`:

```bash
set -a
. ./.env
set +a
./mvnw spring-boot:run
```

`WEATHER_AI_API_URL` y `WEATHER_AI_MODEL` tienen valores predeterminados. Si
`WEATHER_AI_API_KEY` está vacía, el servidor puede arrancar, pero `POST /api/ai/heat-advice`
responde HTTP 503 hasta configurar una clave válida. La clave del proveedor solo se usa en el
backend y nunca debe ponerse en `frontend/apps/mobile/.env`.

El asistente IA también se configura fuera del código mediante `WEATHER_AI_API_URL`,
`WEATHER_AI_API_KEY` y `WEATHER_AI_MODEL`. En concreto, `WEATHER_AI_API_KEY` no debe copiarse en
`.env.example` con un valor real ni aparecer en el navegador. La integración y su esquema de
mensajes están descritos en [P11: integración real de IA](entregables/p11-ia-integracion/README.md).

Las teselas se descargan de OpenStreetMap la primera vez y se guardan en `backend/.cache/teselas`
(no se versiona; se cambia con la variable `WEATHER_TESELAS_CACHE`). Solo se sirven las que cubren
Málaga. El proveedor, el `User-Agent` con el que se identifica el servidor y la caducidad están en
`weather.teselas` de `application.yaml`.

Si la base de datos no tiene calles, o las que tiene son de hace más de siete días, al arrancar se
descargan todas las de Málaga de Overpass, que es un servicio compartido y gratuito. En local basta
con hacerlo una vez: para no repetir la descarga, pon `WEATHER_HEAT_SCHEDULE_URBAN=-` en `.env`
y expórtala como el resto, o ponla en la configuración de ejecución del IDE. Así se desactivan la carga al
arrancar y la semanal. `POST /api/ingestion/urban` las carga a mano con el token de cualquier cuenta:
regístrate con `POST /api/v1/usuarios` e inicia sesión con `POST /api/v1/sesiones`.

Comprobaciones:

| Comando | Qué hace |
| --- | --- |
| `./mvnw verify` | Todo lo que comprueba la CI: formato (Spotless), pruebas unitarias y de integración, SpotBugs y cobertura mínima del 70 % (JaCoCo) |
| `./mvnw spotless:apply` | Formatea el código Java (google-java-format, estilo AOSP) |
| `./mvnw test` | Solo las pruebas unitarias, sin Docker ni comprobación de cobertura |

Las pruebas unitarias se llaman `*Test` y las de integración `*IT`. Las de integración arrancan su
propia base de datos con Testcontainers, así que Docker tiene que estar en marcha.

## Migraciones de la base de datos

El esquema solo lo cambia Flyway, con los archivos de `backend/src/main/resources/db/migration/`.
Hibernate no crea tablas: solo comprueba al arrancar que las entidades coinciden con ellas
(`ddl-auto: validate`), así que una entidad sin su migración hace fallar el arranque y las pruebas.
Cada historia de usuario crea las tablas que necesita con su propia migración, en su pull request.

- **Nombre:** `V<n>__<área>_<acción>.sql`, en minúsculas y con guiones bajos, por ejemplo
  `V2__usuarios_crear_tabla.sql`. Flyway las aplica en orden de versión.
- **Contenido:** un cambio por migración, que empieza con un comentario que dice qué crea y para
  qué HU.
- **Una migración que ya está en `main` no se edita nunca.** Flyway guarda una suma de control de
  cada migración aplicada y no arranca si el archivo cambia. Cualquier ajuste va en una migración
  nueva.
- **Antes de abrir la pull request,** actualiza tu rama con `main`. Si otra persona ya ha usado tu
  número de versión, renombra la tuya al siguiente libre.
- **Pruebas:** `DatabaseMigrationIT` aplica todas las migraciones sobre un PostGIS vacío. Si tu
  migración tiene reglas (claves únicas, valores obligatorios), pruébalas en el `*IT` de su módulo.

Si Flyway falla al arrancar en local, suele ser por uno de estos dos motivos:

- `Migration checksum mismatch`: has cambiado una migración que ya estaba aplicada en tu base
  local.
- `Detected resolved migration not applied to database`: ha llegado de `main` una migración con un
  número menor que otra que ya aplicaste desde tu rama.

En los dos casos, si tu base local no tiene nada que quieras conservar, bórrala y deja que se vuelva
a crear:

```bash
cd backend
docker compose down -v   # borra el contenedor y el volumen con los datos
./mvnw spring-boot:run   # lo crea de nuevo y aplica todas las migraciones
```

## Clientes

```bash
cd frontend
pnpm install
pnpm dev:web      # panel de administración en http://localhost:5173
pnpm dev:mobile   # app móvil con Expo (Expo Go o un emulador)
```

La app móvil pide las teselas del mapa y las recomendaciones IA al servidor, así que este tiene
que estar arrancado. Su dirección se configura en `frontend/apps/mobile/.env` (copia
`.env.example`), porque en un móvil `localhost` es el propio móvil. El asistente aparece al iniciar
sesión; consulta las mediciones de `GET /api/heatmap` y envía la zona elegida a
`POST /api/ai/heat-advice` con el JWT:

| Dónde se ejecuta la app | `EXPO_PUBLIC_API_URL` |
| --- | --- |
| Móvil real con Expo Go | La IP del ordenador en la wifi, por ejemplo `http://192.168.1.20:8080` |
| Emulador de Android | `http://10.0.2.2:8080` |
| Simulador de iOS | `http://localhost:8080` (el valor por defecto) |

Tras cambiar `.env`, reinicia Expo.

La app conserva localmente las teselas que ya ha mostrado en el directorio de caché del dispositivo.
Al volver a solicitar una tesela guardada hace más de siete días, la muestra mientras intenta
actualizarla; las teselas que aún no tiene se siguen pidiendo al servidor. Las respuestas HTTP que
no sean satisfactorias no sustituyen teselas válidas; Android limita a tres los reintentos
automáticos de fallos de red. La app no limita el tamaño ni purga esta caché: el sistema operativo
puede borrarla si necesita espacio, así que no debe tratarse como almacenamiento persistente.

La corrección del tratamiento de errores está parcheada en el código nativo de `react-native-maps`:
Expo Go no la incluye. Para probarla hace falta compilar la app nativa; en Android, con un emulador
disponible, ejecuta desde `frontend`:

```bash
pnpm --filter @weather/mobile exec expo run:android
```

Para iOS se necesita macOS y Xcode; desde `frontend`, ejecuta
`pnpm --filter @weather/mobile exec expo run:ios`.

Comprobaciones, las mismas que el job `frontend` de la CI:

| Comando | Qué hace |
| --- | --- |
| `pnpm format:check` | Comprueba el formato con Prettier (`pnpm format` lo corrige) |
| `pnpm lint` | ESLint |
| `pnpm typecheck` | TypeScript en las dos apps |
| `pnpm test` | Pruebas de las apps que las tengan (hoy, la app móvil con Jest) |
| `pnpm build` | Compila las dos apps |

## Hook pre-commit

`.githooks/pre-commit` formatea los archivos Java (Spotless) y de los clientes (Prettier) que vas a
incluir en el commit y los añade ya formateados. Se instala solo la primera vez que ejecutas
cualquier comando de `./mvnw` (configura `git config core.hooksPath .githooks`). Para instalarlo sin
Maven:

```bash
git config core.hooksPath .githooks
```

Si un archivo tiene a la vez cambios preparados y sin preparar, el hook para el commit para no
mezclarlos. Para saltarlo en un commit concreto: `SKIP_FORMAT=1 git commit ...`. La CI sigue
comprobando el formato igualmente.

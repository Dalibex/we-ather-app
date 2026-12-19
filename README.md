# WEather

WEather es una app móvil para moverte por Málaga a pie con el menor calor posible. Escribes un
origen y un destino y recibes tres rutas (la más corta, la más fresca y una equilibrada) con su
distancia, tiempo y exposición al calor estimada, e indicaciones paso a paso.

Las estimaciones combinan datos abiertos de mapas y meteorología con los reportes de los propios
usuarios, que cuentan cómo perciben el calor en cada punto para ayudar a los demás.

Proyecto del grupo NeoForge.

## Estado actual

El proyecto está en su fase inicial: el repositorio tiene su base (documentación, plantillas e
integración continua) y el esqueleto de cada parte. Ya incorpora algunas funcionalidades iniciales, pero todavía no
implementa todas las historias de usuario. No hay versión publicada.

| Parte | Carpeta | Estado |
| --- | --- | --- |
| Servidor | `backend/` | Spring Boot con PostgreSQL y PostGIS: health check, teselas del mapa base de Málaga con caché e ingesta de los datos del mapa de calor (Open-Meteo cada hora, OpenStreetMap semanal), generación horaria del mapa de calor interno por zona, lectura de ese mapa para el motor de rutas, autenticación JWT y endpoint del asistente IA de prevención del calor |
| App móvil | `frontend/apps/mobile/` | Expo: bienvenida, registro con validaciones, inicio y cierre de sesión, mapa base de Málaga y asistente IA para consultar recomendaciones preventivas según las mediciones de una zona; el mapa base también se puede consultar sin cuenta |
| Panel de administración | `frontend/apps/web/` | Esqueleto: Vite y React con una pantalla inicial |

## Puesta en marcha

Necesitas JDK 25, Docker, Node.js 24 y pnpm. Los pasos completos están en
[docs/development.md](docs/development.md); en resumen:

```bash
# Servidor
cd backend && cp .env.example .env && ./mvnw spring-boot:run

# Clientes, en otra terminal desde la raíz
cd frontend && pnpm install && pnpm dev:web
```

## Documentación

- [ConOps](docs/entregables/p01-tropos-conops/conops.md): propósito, actores, objetivos y alcance
  (MoSCoW).
- [Diagrama Tropos](docs/entregables/p01-tropos-conops/diagrama-tropos.png): dependencias entre
  actores y objetivos.
- [Práctica 3-6: Gestión](docs/entregables/p03-06-gestion/gestion-practicas-3-6.md):
  priorización, planificación del Sprint 1, métricas y proceso Scrum.
- [Política de privacidad](docs/privacidad.md): qué datos trata la app, durante cuánto tiempo y
  cómo ejercer tus derechos.
- [Atribuciones](docs/atribuciones.md): recursos de terceros que usa la app y su autoría.
- [Desarrollo local](docs/development.md): requisitos, arranque y comprobaciones.
- [Entregables de la asignatura](docs/entregables/README.md): los entregables de las prácticas,
  entre ellos el plan Open Source (P9), la ingeniería de contexto (P10) y la integración de IA
  (P11).
- [Grabaciones de los Scrum Meetings](docs/entregables/dailies/README.md): dónde están y cómo pedir
  acceso.

## Contribuir

- [Guía de contribución](CONTRIBUTING.md): roles, eventos, ramas, commits, issues y pull requests.
- [Código de conducta](CODE_OF_CONDUCT.md).
- [Política de seguridad](SECURITY.md): cómo informar de una vulnerabilidad.
- [Changelog](CHANGELOG.md): cambios de cada versión.

## Licencia

[MIT](LICENSE).

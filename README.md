<div align="center">

<img src="web/public/logo.webp" alt="Logo" width="88" />

# Tablero de Limpieza

**Organiza la limpieza de un local en un tablero semanal y avisa a cada trabajador, en su celular, qué zonas le tocan hoy.**

[![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)](#tecnologías)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.4-6DB33F?logo=springboot&logoColor=white)](#tecnologías)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1?logo=postgresql&logoColor=white)](#tecnologías)
[![Vue](https://img.shields.io/badge/Vue-3-4FC08D?logo=vuedotjs&logoColor=white)](#tecnologías)
[![TypeScript](https://img.shields.io/badge/TypeScript-6-3178C6?logo=typescript&logoColor=white)](#tecnologías)
[![Tailwind CSS](https://img.shields.io/badge/Tailwind_CSS-4-06B6D4?logo=tailwindcss&logoColor=white)](#tecnologías)
[![PWA](https://img.shields.io/badge/PWA-instalable-5A0FC8?logo=pwa&logoColor=white)](#pwa-offline-y-notificaciones)
[![Docker](https://img.shields.io/badge/Docker-compose-2496ED?logo=docker&logoColor=white)](#con-docker-un-solo-comando)
[![Tests](https://img.shields.io/badge/tests-62_en_verde-success)](#tests)

[Funcionalidades](#funcionalidades) · [Capturas](#capturas) · [Arquitectura](#arquitectura) · [Correr en local](#correr-en-local) · [Despliegue](#despliegue)

<br />

<img src="docs/screenshots/hero.webp" alt="Tablero semanal del administrador en PC y vista 'Hoy' del trabajador en el celular" width="100%" />

</div>

---

## El problema

En un local con ~6 personas de limpieza, la asignación de zonas se hacía a mano, en papel o por WhatsApp: siempre le tocaba lo mismo a los mismos, nadie sabía qué se hizo y cuando alguien faltaba había que reorganizar todo de memoria.

**Tablero de Limpieza** lo resuelve con una sola app web instalable:

- 🧑‍💼 **El jefe** arma la semana en un tablero tipo Trello (o deja que la app la genere sola), registra faltas y ve el avance con fotos.
- 🧹 **Cada trabajador** abre la app en su celular, ve *"Hoy te toca"*, marca el checklist, sube una foto y toca **Hecho**.

## Funcionalidades

### Administrador
- **Tablero semanal con drag & drop**: vista *por día* o *por trabajador*. Mover una tarjeta cambia el día o la persona.
- **Generar semana automáticamente** con un algoritmo de **rotación justa** ([ver abajo](#cómo-reparte-generar-semana)).
- **Copiar la semana anterior** y **limpiar la semana** (solo lo pendiente).
- **Ausencias**: al registrar una falta, sus zonas de ese día se **reasignan solas** entre los demás.
- **Compartir por WhatsApp**: genera el mensaje del día listo para enviar.
- **Resumen con indicadores** por semana o mes: cumplimiento del equipo y de cada trabajador, tendencia de 8 semanas, hora promedio en que terminan, % de tareas con foto, faltas y las zonas que más quedan sin hacer (no penaliza los días que todavía no llegan).
- **Fotos y checklist** de cada tarea, con miniaturas en las tarjetas.
- Gestión de **zonas** (dificultad 1–3, días en que tocan, checklist) y **trabajadores** (usuario + PIN, color, activar/desactivar).

### Trabajador (pensado para el celular)
- **"Hoy te toca"** con botones grandes y textos claros.
- **Checklist** que se guarda al tocar cada ítem.
- **Foto con la cámara**: se comprime en el celular antes de subirla (máx. 1280 px y ≤ 500 KB).
- **"Mi semana"** y cambio de PIN.
- **Notificaciones push**: aviso a las 6:00 con las zonas del día y cuando el jefe le asigna algo nuevo.
- **Funciona sin señal**: muestra lo último que cargó.

## Capturas

<div align="center">

**Trabajador en el celular** — login, "Hoy", detalle con checklist y "Mi semana"

<img src="docs/screenshots/mobile.webp" alt="Pantallas del trabajador en el celular" width="100%" />

</div>

<table>
  <tr>
    <td width="50%"><img src="docs/screenshots/tarjeta.webp" alt="Detalle de una tarea con la foto subida por el trabajador" /><br /><sub><b>Detalle de la tarea</b>: estado, nota y la foto que subió el trabajador.</sub></td>
    <td width="50%"><img src="docs/screenshots/por-trabajador.webp" alt="Tablero agrupado por trabajador" /><br /><sub><b>Vista por trabajador</b>: arrastrar una tarjeta cambia a quién le toca.</sub></td>
  </tr>
  <tr>
    <td width="50%"><img src="docs/screenshots/whatsapp.webp" alt="Mensaje del día para WhatsApp" /><br /><sub><b>Compartir por WhatsApp</b>: el mensaje del día, listo para enviar.</sub></td>
    <td width="50%"><img src="docs/screenshots/resumen.webp" alt="Resumen de cumplimiento por trabajador" /><br /><sub><b>Resumen</b>: % de cumplimiento de cada persona en la semana.</sub></td>
  </tr>
</table>

<details>
<summary><b>El panel del jefe también funciona en el celular</b></summary>
<br />
<div align="center"><img src="docs/screenshots/mobile-admin.webp" alt="Tablero del administrador en el celular" width="300" /></div>
</details>

## Arquitectura

```mermaid
flowchart LR
    subgraph Usuarios
        A["🧑‍💼 Jefe<br/>(PC o celular)"]
        W["🧹 Trabajadores<br/>(celular, PWA)"]
    end

    subgraph Render
        PWA["Vue 3 PWA<br/>Static Site"]
        API["Spring Boot API<br/>JWT · Flyway"]
        JOB["⏰ Aviso 6:00"]
    end

    DB[("PostgreSQL<br/>Neon")]
    CDN["☁️ Cloudinary<br/>fotos"]
    PUSH["🔔 Web Push<br/>(FCM / APNs)"]
    CRON["cron-job.org<br/>ping cada 10 min"]

    A --> PWA
    W --> PWA
    PWA -- "REST + JSON" --> API
    API --> DB
    API -- "sube / borra" --> CDN
    PWA -. "muestra miniaturas" .-> CDN
    API -- "VAPID" --> PUSH
    PUSH -. "notificación" .-> W
    JOB --> API
    CRON -. "mantiene despierto" .-> API
```

Es un **monorepo** con dos proyectos independientes que se despliegan por separado:

```
tablero-limpieza/
├── backend/   API REST · Java 21 · Spring Boot 3.4
└── web/       PWA · Vue 3 · TypeScript · Vite
```

Todo corre en **planes gratuitos** (Render, Neon, Cloudinary y cron-job.org).

## Tecnologías

| Capa | Stack |
|---|---|
| **Backend** | Java 21 · Spring Boot 3.4 (Web, Security, Data JPA, Validation) · JWT (jjwt) · Flyway · PostgreSQL 16 |
| **Frontend** | Vue 3 (`<script setup>`) · TypeScript · Vite · Pinia · Vue Router · Tailwind CSS 4 · vue-draggable-plus · dayjs · lucide |
| **PWA** | vite-plugin-pwa (Workbox, `injectManifest`) · Web Push con VAPID · caché *network-first* para "Hoy" |
| **Archivos** | Cloudinary (miniaturas con transformaciones en la URL) · compresión en el navegador con `browser-image-compression` |
| **Tests** | JUnit 5 · AssertJ · Mockito · MockMvc · **Testcontainers** (PostgreSQL real) |
| **Infra** | Docker (imágenes multi-stage para API y web) · Docker Compose · Render (Web Service + Static Site) · Neon · cron-job.org |

## Detalles técnicos destacados

### Cómo reparte "Generar semana"
No es aleatorio. Para cada día toma las zonas que tocan ese día, **de la más pesada a la más liviana**, y le da cada zona al trabajador disponible que:

1. tiene **menos zonas ese día** (todos reciben algo cada día antes de que alguien reciba una segunda),
2. a igualdad, lleva **menos carga** esa semana (suma de dificultad),
3. a igualdad, hizo **menos veces esa zona** en las últimas 4 semanas,
4. a igualdad, hace **más tiempo** que no la hace.

Nunca asigna a quien tiene una **ausencia** ese día ni a trabajadores desactivados, y no toca lo ya **hecho**. La lógica vive en una clase pura (`RotationPlanner`, sin Spring) cubierta por tests unitarios.

### Seguridad
- Login con **usuario + contraseña** (jefe) o **usuario + PIN** (trabajadores), con **BCrypt**.
- **Bloqueo de 15 minutos** tras 5 intentos fallidos.
- **JWT stateless** (8 h para el jefe, 30 días para trabajadores); un usuario desactivado pierde el acceso al instante.
- Un trabajador solo puede modificar **sus propias** tareas y **solo las de hoy** (hora de Lima).
- CORS limitado al dominio de la web; secretos solo en variables de entorno.

### PWA, offline y notificaciones
- **Instalable** en Android e iPhone, con ícono propio y aviso cuando hay una versión nueva.
- El service worker guarda "Hoy" y "Mi semana": **sin señal** se muestran los últimos datos con un aviso.
- **Web Push sin Firebase**: el backend firma con VAPID y cifra con `aes128gcm`; las suscripciones vencidas (404/410) se borran solas.
- El aviso *"Te asignaron: Baños"* se envía **después del commit** (`@TransactionalEventListener` + `@Async`): si la operación falla no se avisa, y el jefe no espera a Google.

### Pensado para un plan gratuito
- El backend en Render "duerme" tras 15 min: la web muestra *"Despertando el servidor…"* y reintenta sola. Un ping cada 10 min lo mantiene despierto.
- Pool de 3 conexiones y JVM ajustada para 512 MB de RAM.
- Las fotos se comprimen en el celular antes de subir (de varios MB a ≤ 500 KB) para cuidar los créditos de Cloudinary.
- **Limpieza automática** cada madrugada: borra las fotos de más de 90 días (configurable) y las que quedaron sin tarjeta. Las tarjetas y su historial se conservan.

## Correr en local

### Con Docker (un solo comando)

**Requisito:** Docker. Levanta la base de datos, la API y la web:

```bash
docker compose up --build
```

| Servicio | URL |
|---|---|
| Web (PWA) | http://localhost:8081 — entra con `admin` / `admin1234` |
| API | http://localhost:8080/api/health |
| PostgreSQL | dentro de la red de Docker (volumen `pgdata`) |

- `backend/Dockerfile`: build multi-stage (Maven → JRE 21 Alpine). Es la misma imagen que corre en producción en Render.
- `web/Dockerfile`: build multi-stage (Node 22 → nginx) con *fallback* de SPA y `sw.js` sin caché.
- Sin Cloudinary, las fotos se guardan en el volumen `uploads`. Para borrar todos los datos: `docker compose down -v`.

### Sin Docker (para desarrollar)

**Requisitos:** Java 21, Maven, Node 22+ y Docker (solo para la base de datos).

```bash
# 1. Base de datos
cd backend
docker compose up -d

# 2. Backend (http://localhost:8080)
cp src/main/resources/application-local.yml.example src/main/resources/application-local.yml
SPRING_PROFILES_ACTIVE=dev mvn spring-boot:run

# 3. Web (http://localhost:5173)
cd ../web
cp .env.example .env.local
npm install
npm run dev
```

Entra con el admin definido en `application-local.yml`. En el perfil `dev`, si no hay Cloudinary configurado, las fotos se guardan en `backend/uploads/`. Para notificaciones en local genera llaves con `npx web-push generate-vapid-keys`.

## Tests

```bash
cd backend
mvn test
```

**62 tests**: unitarios (rotación, reglas del trabajador, autenticación, push) e integración de punta a punta con **PostgreSQL real vía Testcontainers** (cada fase del proyecto tiene su suite). Incluye un test que **cifra y envía un Web Push real** a un servidor HTTP local para validar VAPID + `aes128gcm`.

## Despliegue

| Pieza | Servicio | Configuración |
|---|---|---|
| Base de datos | **Neon** | Connection string *pooled* con `sslmode=require` |
| API | **Render** (Docker, plan Free) | Root directory `backend`, health check `/api/health` |
| Web | **Render** Static Site | Root `web`, build `npm ci && npm run build`, publish `dist`, variable `VITE_API_URL`, rewrite `/*` → `/index.html` |
| Fotos | **Cloudinary** | `CLOUDINARY_URL` |
| Keep-alive | **cron-job.org** | `GET /api/health` cada 10 min |

Variables del backend: `DATABASE_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`, `ADMIN_USERNAME`, `ADMIN_PASSWORD`, `WEB_ORIGIN`, `CLOUDINARY_URL`, `VAPID_PUBLIC_KEY`, `VAPID_PRIVATE_KEY`, `VAPID_SUBJECT`, `TZ=America/Lima` y, opcional, `PHOTO_RETENTION_DAYS` (default 90).

Cada `git push` a `main` vuelve a desplegar la API y la web automáticamente.

---

<div align="center">

Hecho por **[@JefreySanchez20](https://github.com/JefreySanchez20)** 🇵🇪

</div>

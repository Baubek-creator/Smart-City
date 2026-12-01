# Smart Shymkent

Municipal services platform for the city of Shymkent — citizen complaint management,
GIS mapping, an AI assistant, task routing, appointment booking, dashboards, GPS fleet
monitoring, an open data portal, and AI-based analysis and forecasting, built as a
Spring Boot **modular monolith** with a single React SPA. This repository implements
the "v2, Simplified" solo-developer roadmap, extended with 10 concrete, working
"mini-projects" (see below) that make up the bulk of what's demoable today.

## Status

The ten mini-projects below have backend endpoints and React pages. The staff admin page
lists users and audit entries and supports changing user status. Full administration is a separate
roadmap item. The project also includes SMTP notifications and a Docker Compose
configuration for production.

See [CONTINUATION.md](./CONTINUATION.md) for the original implementation notes.

### The 10 mini-projects

| # | Mini-project | Where |
|---|---|---|
| 1 | Report a city problem (photo, address, category, status tracking) | `complaint` module |
| 2 | AI assistant chatbot (kk/ru/en) | `ai` module |
| 3 | Analytics dashboard | `dashboard` module |
| 4 | Поручения — task/directive control system | `task` module |
| 5 | GIS map of city problems | `gis` module |
| 6 | Service booking with QR code | `appointment` module |
| 7 | AI auto-analysis of complaints (category/urgency/department) | `ai` module |
| 8 | GPS fleet monitoring | `fleet` module (new) |
| 9 | Open Data portal | `opendata` module (new) |
| 10 | AI forecasting of complaint volume | `ai` module |

Full detail — exact endpoints, exact pages, and what's simplified and why for each one
— is in [`CONTINUATION.md`](./CONTINUATION.md#the-10-mini-projects).

## Quick start

```bash
cp env.example.txt .env
docker compose up --build
```

(Named `env.example.txt` rather than `.env.example` so it survives extraction on
Windows without tripping Defender's filename heuristic for `.env*` files — just rename
your copy to `.env`.)

Frontend (hot reload): http://localhost:5173
Backend API directly: http://localhost:8080/api
Health check: http://localhost:8080/actuator/health

Seeded staff accounts (dev profile only, password `Passw0rd!2026`, one per role) are
created automatically on first startup — see `DevStaffAccountSeeder`. A citizen account
can be created via the normal registration screen.

See [`docs/runbooks/local-development-setup.md`](./docs/runbooks/local-development-setup.md)
for details, troubleshooting, and how to run things outside Docker.

## Verification

- Frontend: run `npm ci`, `npm run lint`, `npm run format:check`, and `npm run build` from `frontend/`.
- Backend: run `gradle test` from `backend/` using Java 21 and Gradle 8.10.
- Complaint flow: start the dev database and backend with `docker compose up --build --wait postgres backend`,
  then run `node --test infrastructure/tests/complaint-flow.test.mjs` from the repository root with Node 22 or later.
  Use a test database with email verification disabled. On a fresh database the test enrolls the seeded roads
  employee in MFA. For an already enrolled employee, set `TEST_STAFF_TOTP_SECRET` for that test account.
  Set `BASE_URL` if the backend is running on a port other than 8080.

Forecasts start next month and use complete months in Shymkent local time. Months without complaints
after the first observed month count as zero. Failed SMTP sends are retried twice, after 15 seconds and
then after 1 minute. Pending retries are held in memory and are lost on application restart.

## Architecture

```
React SPA (CitizenLayout / StaffLayout, role-based routing)
        │ REST/JSON
Spring Boot modular monolith
  auth · user · referencedata · complaint · filestorage · task · appointment
  gis · ai · dashboard · fleet · opendata · report · notification · audit · admin · shared
        │ JDBC
PostgreSQL 16 + PostGIS 3.4 + pgvector (one instance, one DB, schema per module)
```

Modules never reach into each other's repositories directly — they talk through
interfaces and in-process domain events (`shared/event/`, see
[ADR 0003](./docs/architecture-decision-records/0003-in-process-events-over-broker.md)).

## Repository layout

```
backend/     Spring Boot 3 (Java 21), Gradle Kotlin DSL, one module per business area
frontend/    React 19 + TypeScript + Vite, PWA-enabled
infrastructure/  Dockerfiles, nginx config, docker-compose.prod.yml, backup/restore scripts
docs/        Architecture decision records + operational runbooks
```

## Documentation

- [`CONTINUATION.md`](./CONTINUATION.md) — what's built, what's next, the full
  mini-project mapping, and exactly how everything was verified.
- [`docs/architecture-decision-records/`](./docs/architecture-decision-records/) — the
  handful of real architectural choices made so far, and why.
- [`docs/runbooks/`](./docs/runbooks/) — local setup, backup/restore.
- `backend/src/main/java/.../<module>/package-info.java` — for every not-yet-built
  module, exactly what the roadmap calls for in each of its four layers.

## AI agent (OpenAI Responses API)

The updated Shymkent AI agent uses a configurable OpenAI model and server-side key. See [`docs/OPENAI_AGENT_SETUP.md`](docs/OPENAI_AGENT_SETUP.md) for setup, API budgets and local tests. No API key is bundled.

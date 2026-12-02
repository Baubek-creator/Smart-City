# Smart Almaty

Municipal services platform for the city of Almaty — citizen complaint management,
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
cp env.example.txt .env      # then set DEV_STAFF_PASSWORD and the database passwords
docker compose up --build
```

On Windows `start.cmd` does the same and waits until everything is healthy, `stop.cmd` stops the
stack and keeps the data. `start-pilot.cmd` and `stop-pilot.cmd` drive the separate pilot containers.

If the backend reports `password authentication failed`, the database volume was created with another
password. Keep the volume and run `infrastructure/scripts/sync-db-password.ps1`: it makes a backup and
sets the password from `.env`.

(Named `env.example.txt` rather than `.env.example` so it survives extraction on
Windows without tripping Defender's filename heuristic for `.env*` files — just rename
your copy to `.env`.)

Frontend (hot reload): http://localhost:5173
Backend API directly: http://localhost:8080/api
Health check: http://localhost:8080/actuator/health

Demo staff accounts exist in the dev profile only: administrator, city executive, and a head and an employee
for each of the four departments (`roads.head@smartalmaty.kz`, `education.staff@smartalmaty.kz` and so
on). Their password is `DEV_STAFF_PASSWORD` at the time an account is first created. Each asks for MFA setup
on first sign-in. A citizen account can be created via the normal registration screen.

See [`docs/runbooks/local-development-setup.md`](./docs/runbooks/local-development-setup.md)
for details, troubleshooting, and how to run things outside Docker.

## How a complaint moves

`SUBMITTED → UNDER_REVIEW → ASSIGNED → IN_PROGRESS → RESOLVED → CLOSED`, with `REJECTED` possible before
the result. Steps may be skipped only up to `IN_PROGRESS`. A result or a rejection needs a comment. The
transition table lives in `ComplaintStatus` and `TaskStatus`.

Every complaint has one task. They change in one transaction: assigning, starting or finishing the task moves
the complaint, finishing or rejecting the complaint closes the task, and a transfer moves both to the new
department. The deadline comes from `org.sla_policies` by category. The district is derived from the
coordinates, and points outside the city are refused. District boundaries: © OpenStreetMap contributors, ODbL.

The local assistant is rule-based: it matches whole words, shows which words it used and says so when it has
no verified answer. The forecast is a moving average with a linear trend, not machine learning.

## Verification

- Frontend: run `npm ci`, `npm run lint`, `npm run format:check`, and `npm run build` from `frontend/`.
- Backend: run `gradle test` from `backend/` using Java 21 and Gradle 8.10.
- Complaint flow: start the dev database and backend with `docker compose up --build --wait postgres backend`,
  then run `node --test infrastructure/tests/complaint-flow.test.mjs` from the repository root with Node 22 or later.
  Use a test database with email verification disabled. On a fresh database the test enrolls the seeded roads
  accounts in MFA and reads their password from `DEV_STAFF_PASSWORD`. For an already enrolled employee, set `TEST_STAFF_TOTP_SECRET` for that test account.
  Set `BASE_URL` if the backend is running on a port other than 8080.

Forecasts start next month and use complete months in Almaty local time. Months without complaints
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
infrastructure/  Dockerfiles, nginx config, docker-compose.prod.yml, internal CA (internal-pki.sh), key rotation (rotate-keys.sh), backup/restore scripts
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

The updated Almaty AI agent uses a configurable OpenAI model and server-side key. See [`docs/OPENAI_AGENT_SETUP.md`](docs/OPENAI_AGENT_SETUP.md) for setup, API budgets and local tests. No API key is bundled.

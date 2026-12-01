# Runbook: local development setup

## Prerequisites
- Docker + Docker Compose v2
- Node 22+ and npm (only if running the frontend outside Docker)
- JDK 21 and Gradle 8.10+ (only if running the backend outside Docker -- see note below)

## First run
```bash
cp env.example.txt .env
# edit .env if you want anything other than the dev defaults

docker compose up --build
```

This builds and starts three containers (`postgres`, `backend`, `frontend`), merging
`docker-compose.yml` with `docker-compose.override.yml` automatically:
- Postgres 16 + PostGIS 3.4 + pgvector, migrated by Flyway on backend startup.
- Backend on `http://localhost:8080` (also reachable through the frontend's dev
  proxy at `http://localhost:5173/api`).
- Frontend: Vite dev server with hot reload at `http://localhost:5173`.

## Running the backend outside Docker
No `gradlew` is committed (see `infrastructure/docker/backend.Dockerfile` for why).
Either:
- Open `backend/` in IntelliJ IDEA -- it detects `build.gradle.kts` and offers to
  generate the wrapper / import the project automatically, or
- Run `gradle wrapper --gradle-version 8.10` once with a locally installed Gradle to
  generate `gradlew`/`gradlew.bat` yourself.

Then point it at a Postgres instance (`docker compose up postgres` is enough) via the
`dev` Spring profile's environment variables (see `application-dev.yml`).

## Running the functional constraint test suite manually
```bash
docker compose up -d postgres
# wait for it to become healthy, then:
PGPASSWORD=app_password psql -h localhost -U app_user -d smart_shymkent \
  -v ON_ERROR_STOP=1 -f backend/src/test/resources/db/functional_constraint_tests.sql
```

## Common issues
- **Backend can't reach Postgres on first boot:** the `depends_on: condition:
  service_healthy` in `docker-compose.yml` should prevent this, but if you see
  connection-refused errors, check `docker compose logs postgres` for extension
  install failures (postgis / pgvector) before assuming it's a backend problem.
- **MFA-pending 403s on every endpoint after a staff login:** expected --
  see ADR-adjacent comments in `MfaEnforcementFilter.java`. Complete enrollment via
  `/auth/mfa-setup` first.

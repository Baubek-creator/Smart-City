# Smart Almaty — Final Project (Full Stack Development)

This file follows the documentation list of the course's *Final Examination Project Requirements*.
The general technical README is [README.md](README.md).

## 1. Project title and team

**Smart Almaty** — a municipal services platform for the city of Almaty.

| Member | Role in the project |
|---|---|
| _Full name — to be filled in_ | _to be filled in_ |

## 2. Brief description

Residents report city problems (potholes, broken street lights, missed waste collection, water
outages) with a photo and a point on the map. The complaint goes to the responsible department,
which turns it into a task with a deadline, works on it and reports the result. The resident
follows the status, gets e-mails and rates the result. Around this core the platform offers
appointment booking with a QR code, a city map, an assistant chat, dashboards, fleet tracking and
open data, in Kazakh, Russian and English.

## 3. Problem statement and target users

City problems are reported through phone calls and messengers. Reports get lost, nobody sees the
deadline, residents do not know what happened, and the city has no reliable numbers.

| User | Need |
|---|---|
| Resident (guest or registered) | Report a problem in a minute, follow it, book an appointment |
| Department employee | One queue of own department's complaints with deadlines and photos |
| Department head | Assign work, transfer complaints, see the department's performance |
| City executive | City-wide picture: volumes, overdue cases, ratings, forecast |
| System administrator | Accounts, access, audit log, removal of old data |

## 4. Aim and objectives

**Aim:** shorten the path from a resident's report to a solved problem and make it visible.

1. Accept complaints from anyone, with location, photo and automatic category suggestion.
2. Route every complaint to a department and create a task with a deadline (SLA).
3. Let staff process, assign, transfer and close work, with history and comments.
4. Keep residents informed (status, e-mail) and collect a rating.
5. Give management dashboards, a map and a forecast.
6. Protect personal data and access (roles, MFA for staff, audit).

## 5. Requirements

### Functional (course F1–F8)

| ID | Requirement | Where |
|---|---|---|
| F1 | Registration, login, logout | `/api/auth/register`, `/login`, `/logout`; pages `/auth/register`, `/auth/login` |
| F2 | Roles and permissions | 7 roles, checked on every endpoint: [docs/access-matrix-ru.md](docs/access-matrix-ru.md) |
| F3 | CRUD of the main entity (complaint) | Create `POST /api/complaints`, read `GET /api/complaints`, `/{id}`, update `PATCH /{id}/status`, `PATCH /{id}/reassign`, delete `DELETE /{id}` |
| F4 | Related data | Complaint → category, department, district, task, attachments, status history |
| F5 | Search, filtering, pagination | Queue filtered by status and department, `page`/`size` paging |
| F6 | Client and server validation | Form checks and `zod` schemas in React, Bean Validation and domain rules in Spring |
| F7 | Loading, success, empty, validation, error states | Every list and form; messages in three languages |
| F8 | Administration | `/staff/admin`: users, enable/disable, sessions, MFA reset, audit log; `/staff/team`: invitations |

**Deleting a complaint.** Only a system administrator may delete, and only a complaint that is
closed or rejected and has not changed for 90 days. Active or recent complaints are refused with
409 by the server, and the interface shows from which date deletion becomes possible.

### Non-functional

| Area | Requirement |
|---|---|
| Security | Argon2id passwords, breached-password check, JWT RS256, refresh rotation, MFA for staff, OWASP ASVS 5.0 L2 self-check 98% ([docs/security.md](docs/security.md)) |
| Privacy | Public map and open data only show aggregates of 10 or more; map tiles go through our server |
| Reliability | Transactions keep complaint, task and deadline consistent; mail outbox with retries; backups |
| Usability | Responsive layout, keyboard navigation, labels, three languages, light and dark theme, PWA |
| Performance | Paging (max 100), rate limits, cached tiles |

## 6. User roles

`CITIZEN`, `DEPARTMENT_STAFF`, `DEPARTMENT_HEAD`, `CITY_EXECUTIVE`, `SYSTEM_ADMINISTRATOR`,
`GIS_ANALYST`, `KNOWLEDGE_CURATOR` (the last two can only sign in so far). Guests use the public
part without an account. The full matrix of 68 endpoints is generated from the code:
[docs/access-matrix-ru.md](docs/access-matrix-ru.md).

## 7. Main use cases

1. **Report and follow a problem.** A resident submits a complaint with a photo and a map point →
   the system suggests the category, finds the district, creates a task with a deadline → the
   resident sees the status and gets e-mails.
2. **Process a complaint.** An employee opens the queue, starts work (the task is assigned to
   them), resolves it with a comment → the resident is notified and rates the result.
3. **Manage work.** A head assigns or reassigns tasks, transfers a complaint to another
   department, invites employees.
4. **Book an appointment.** Staff open time slots; a resident books one and shows the QR code;
   staff find the booking by code and mark the visit.
5. **Administer.** The administrator disables accounts, ends sessions, resets MFA, reads the audit
   log and deletes old finished complaints.

## 8. Technologies and why

| Layer | Technology | Why |
|---|---|---|
| Frontend | React 19, TypeScript, Vite, React Router, Axios, zod, i18next, Leaflet | Typed components, fast builds, form validation, three languages, maps |
| Backend | Java 21, Spring Boot 4.1, Spring Security, Spring Data JPA, Flyway | Mature security, transactions, layered structure, versioned schema |
| Database | PostgreSQL 16 + PostGIS | Relational integrity and spatial queries (district by point, map) |
| Auth | JWT RS256, Argon2id, TOTP | Stateless access tokens, strong password hashing, staff MFA |
| Infrastructure | Docker Compose, nginx, ClamAV, Vector | One-command start, TLS, malware scan, separate log store |
| Tests | JUnit 5, Mockito, Node test runner, Playwright | Unit, API and browser tests |

Architecture decisions: [docs/architecture-decision-records](docs/architecture-decision-records).

## 9. System architecture

```mermaid
flowchart LR
  B[Browser: React SPA] -- HTTPS /api, /tiles --> N[nginx]
  N -- HTTPS + client certificate --> A[Spring Boot backend]
  N -- tiles, cached --> T[(OpenStreetMap / Esri)]
  A -- TLS + client certificate --> P[(PostgreSQL + PostGIS)]
  A -- Unix socket --> C[ClamAV]
  A -- STARTTLS --> M[SMTP]
  A -- mutual TLS --> L[(Log store)]
  A -- HTTPS, allowlist --> X[AI provider, breached-password API]
```

In development (`start.cmd`) the Vite dev server replaces nginx and the backend speaks plain
HTTP inside Docker. Detailed picture: [docs/figures/fig04_architecture_modular_monolith.png](docs/figures/fig04_architecture_modular_monolith.png).

**Backend layers** (each module: `presentation` → `application` → `domain` → `infrastructure`):

| Course layer | In this project |
|---|---|
| Routes and controllers | `*/presentation/*Controller.java` |
| Services | `*/application/*UseCase.java` |
| Models / entities | `*/domain/*.java` |
| Middleware | `auth/infrastructure/*Filter.java`, `audit/infrastructure/RejectedInputFilter.java` |
| Validators | DTOs with Bean Validation in `*/presentation/dto`, domain rules such as `ComplaintStatus`, `ComplaintRetention` |
| Database access | `*/infrastructure/*Repository.java`, JdbcTemplate with parameters |
| Errors | `shared/exception/GlobalExceptionHandler.java` (one JSON format, no stack traces) |

## 10. Modules

| Module | Responsibility |
|---|---|
| auth, user | Registration, login, sessions, MFA, invitations, profiles |
| complaint | Complaints, attachments, status history, rating, deletion of old ones |
| task | Tasks from complaints, assignment, comments, SLA escalation |
| appointment | Time slots, bookings, QR codes, visits |
| referencedata | Districts, departments, categories, services |
| gis, fleet | Public and staff maps, vehicle positions |
| dashboard, ai | Statistics, forecast, assistant, complaint classification |
| opendata | Public datasets |
| notification, audit, admin | E-mail outbox, audit log, administration |

## 11. Data model

48 tables in 12 PostgreSQL schemas, created by Flyway migrations V1–V25. Core entities:

```mermaid
erDiagram
  USERS ||--o| CITIZENS : "is"
  USERS ||--o| STAFF_PROFILES : "is"
  DEPARTMENTS ||--o{ STAFF_PROFILES : employs
  DEPARTMENTS ||--o{ CATEGORIES : "handles by default"
  CATEGORIES ||--|| SLA_POLICIES : "has deadline"
  USERS ||--o{ COMPLAINTS : submits
  CATEGORIES ||--o{ COMPLAINTS : classifies
  DEPARTMENTS ||--o{ COMPLAINTS : "is responsible for"
  DISTRICTS ||--o{ COMPLAINTS : "contains"
  COMPLAINTS ||--o{ ATTACHMENTS : has
  COMPLAINTS ||--o{ STATUS_HISTORY : has
  COMPLAINTS ||--|| TASKS : "becomes"
  USERS ||--o{ TASKS : "is assigned"
  TASKS ||--o{ TASK_COMMENTS : has
  DEPARTMENTS ||--o{ SERVICES : offers
  SERVICES ||--o{ TIME_SLOTS : has
  TIME_SLOTS ||--o{ APPOINTMENTS : "is booked by"
  USERS ||--o{ APPOINTMENTS : books
  USERS ||--o{ SESSIONS : has
  USERS {
    uuid id PK
    string email UK
    string password_hash "Argon2id"
    string role
    string status
  }
  COMPLAINTS {
    uuid id PK
    string reference_number UK
    uuid citizen_id FK
    uuid category_id FK
    uuid department_id FK
    uuid district_id FK
    string status
    geography geolocation
    timestamp sla_due_at
  }
  TASKS {
    uuid id PK
    uuid complaint_id FK
    uuid assignee_id FK
    string status
  }
  DISTRICTS {
    uuid id PK
    string code UK
    geometry boundary "8 districts of Almaty"
  }
```

Constraints: primary and foreign keys, unique e-mail, reference number and codes, `NOT NULL` and
`CHECK` constraints, triggers (attachment limit, booking limit, append-only audit), indexes in
`V5__add_indexes.sql` and later migrations. Full diagram:
[docs/figures/fig05_er_diagram.png](docs/figures/fig05_er_diagram.png).

## 12. API documentation

- Swagger UI (development profile): http://localhost:8080/swagger-ui/index.html, OpenAPI JSON:
  http://localhost:8080/v3/api-docs. Sign in with `POST /api/auth/login`, copy `accessToken` into
  **Authorize**. Switched off in production.
- Endpoint and permission list: [docs/access-matrix-ru.md](docs/access-matrix-ru.md).
- Errors always have the form `{"errorCode", "message", "timestamp", "path", "fieldErrors"}`.
  Status codes: 200, 201, 204, 400, 401, 403, 404, 409, 413, 429.

## 13. Running locally

Requirements: Docker Desktop, Windows (or any OS with Docker Compose).

```powershell
copy env.example.txt .env   # then fill in the passwords, see section 14
.\start.cmd                 # builds and starts PostgreSQL, backend and frontend
```

Open http://localhost:5173. `stop.cmd` stops everything and keeps the data.
Production-like stack with TLS: see the header of `infrastructure/docker-compose.prod.yml`.

## 14. Environment variables

| Variable | Meaning | Example |
|---|---|---|
| `DB_NAME`, `DB_USER`, `DB_PASSWORD` | Database and its owner | `smart_shymkent`, `app_user` |
| `DB_APP_PASSWORD` | Password of the restricted runtime role `smart_shymkent_app` | random |
| `DB_EXPOSED_PORT`, `BACKEND_EXPOSED_PORT` | Host ports | `5433`, `8080` |
| `SPRING_PROFILES_ACTIVE` | `dev` locally, `prod` in production | `dev` |
| `DEV_STAFF_PASSWORD` | Password of the demo staff accounts (dev only) | random, 12+ characters |
| `JWT_PRIVATE_KEY`, `JWT_PUBLIC_KEY` | Token signing keys; empty in dev = generated at start | |
| `MFA_ENCRYPTION_KEY` | Key for TOTP secrets and queued mail (production) | 32 bytes, base64 |
| `CORS_ALLOWED_ORIGINS` | Allowed site origin | `http://localhost:5173` |
| `AI_PROVIDER`, `OPENAI_API_KEY`, `AI_PROVIDER_API_KEY` | Optional external assistant | `local` |
| `MAIL_*`, `PUBLIC_URL` | SMTP and links in e-mails | |

All values live in `.env` (ignored by Git). Production keeps secrets in separate files
(`infrastructure/scripts/generate-secrets.sh`).

## 15. Database creation and seed data

The database is created by the PostgreSQL container on first start; Flyway applies
`backend/src/main/resources/db/migration/V1…V25` when the backend starts. Reference data (roles,
departments, categories, 8 districts, services, open datasets, assistant articles) comes from the
migrations. In the `dev` profile the backend also creates demo staff accounts and 140 demo
complaints over the last 6 months. Reset: `docker compose down -v` (deletes the data), then
`start.cmd`.

## 16. Tests

| Type | What | Command |
|---|---|---|
| Unit | Business rules, security, validation (85 tests) | `cd backend` then `gradle test` (Java 21; use a path without Cyrillic letters) |
| Integration / API | Complaint, task, deadline, booking, invitation, deletion flows against the running API and database | `node --test infrastructure/tests/complaint-flow.test.mjs` with `BASE_URL=http://localhost:8080` and `DEV_STAFF_PASSWORD` set |
| Database | Constraints and triggers | `psql -f backend/src/test/resources/db/functional_constraint_tests.sql` |
| Authentication and access | Login, MFA, sessions, refresh, roles | Part of the unit tests (`SessionAssuranceTest`, `ControllerAuthorizationTest`, …) and the API flow |
| Frontend unit | Registration form rules | `cd frontend` then `npm test` |
| End-to-end | 20 browser scenarios: registration, complaint, staff resolution, appointments, security | `cd frontend` then `npx playwright test` (starts Vite on port 15173; set `TEST_DEV_STAFF_PASSWORD`, `TEST_MAILPIT_URL`) |
| Static checks | Lint, format, types, build | `npm run lint`, `npm run format:check`, `npx tsc -b`, `npm run build` |

Latest results (2 December 2026): JUnit 85 passed, 2 skipped; API 4 of 4; SQL 6 of 6;
Playwright 20 of 20.

## 17. Production URL

The system is deployed on the local computer, as the course requires: http://localhost:5173
(API http://localhost:8080/api).

## 18. Test accounts

| Role | Login |
|---|---|
| System administrator | `admin@smartalmaty.kz` |
| City executive | `executive@smartalmaty.kz` |
| Department head | `roads.head@smartalmaty.kz` (also `utilities.`, `landscaping.`, `education.`) |
| Department employee | `roads.staff@smartalmaty.kz` (also `utilities.`, `landscaping.`, `education.`) |
| GIS analyst / Knowledge curator | `gis.analyst@smartalmaty.kz` / `kb.curator@smartalmaty.kz` |
| Resident | Register at http://localhost:5173/auth/register |

Password: the value of `DEV_STAFF_PASSWORD` in `.env` (given to the examiner separately, never
committed). Staff sign-in asks to scan a QR code with an authenticator app on first login.

## 19. Known limitations and future work

- No eGov sign-in, digital signature or SMS; no PDF or Excel export yet.
- The assistant and classifier are rule-based; an external AI model is optional.
- GIS analyst and knowledge curator roles have no screens of their own yet.
- No secrets vault (ASVS 13.3.1); the public TLS certificate needs a real domain.
- Future: report export, knowledge base editor, GIS layer editor, real GPS trackers.

## 20. Contribution

_To be filled in: who did what (for a team: each member's modules, commits and pull requests)._

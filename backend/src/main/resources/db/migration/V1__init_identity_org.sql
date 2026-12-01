-- =============================================================================
-- V1: Extensions, schemas, config.* helper functions, identity.* and org.* tables
--
-- All ten logical schemas from the original (v1) Database Design document are
-- preserved unchanged here — only physically co-located in one PostgreSQL instance
-- instead of split across databases per service (roadmap v2, section 0 and 1).
-- =============================================================================

-- ---------------------------------------------------------------------------
-- Extensions
-- ---------------------------------------------------------------------------
CREATE EXTENSION IF NOT EXISTS pgcrypto;    -- gen_random_uuid()
CREATE EXTENSION IF NOT EXISTS pg_trgm;     -- fuzzy text search (duplicate detection, KB search)
CREATE EXTENSION IF NOT EXISTS postgis;     -- gis module + complaint geolocation
CREATE EXTENSION IF NOT EXISTS btree_gist;  -- required for the EXCLUDE USING gist slot-overlap guard (Phase 10)
CREATE EXTENSION IF NOT EXISTS vector;      -- pgvector: ai.kb_article_embeddings (Phase 8)

-- ---------------------------------------------------------------------------
-- Schemas (one per module, per the original per-module DB boundary)
-- ---------------------------------------------------------------------------
CREATE SCHEMA IF NOT EXISTS identity;
CREATE SCHEMA IF NOT EXISTS org;
CREATE SCHEMA IF NOT EXISTS complaint;
CREATE SCHEMA IF NOT EXISTS task;
CREATE SCHEMA IF NOT EXISTS appt;
CREATE SCHEMA IF NOT EXISTS gis;
CREATE SCHEMA IF NOT EXISTS ai;
CREATE SCHEMA IF NOT EXISTS notify;
CREATE SCHEMA IF NOT EXISTS audit;
CREATE SCHEMA IF NOT EXISTS config;

-- ---------------------------------------------------------------------------
-- config.* shared helper functions (used as triggers/defaults across every schema)
-- ---------------------------------------------------------------------------

-- Generic "touch updated_at" trigger function, attached to every table below that
-- has an updated_at column.
CREATE OR REPLACE FUNCTION config.set_updated_at()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = now();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- Shared sequence + formatter behind every human-facing reference code
-- (complaint reference numbers, appointment confirmation codes, ...).
-- Format: <PREFIX>-<YEAR>-<6-digit sequence>, e.g. CMP-2026-000123.
CREATE SEQUENCE IF NOT EXISTS config.reference_code_seq;

CREATE OR REPLACE FUNCTION config.generate_reference_code(p_prefix TEXT)
RETURNS TEXT AS $$
BEGIN
    RETURN p_prefix || '-' || to_char(now(), 'YYYY') || '-' ||
           lpad(nextval('config.reference_code_seq')::text, 6, '0');
END;
$$ LANGUAGE plpgsql;

-- ---------------------------------------------------------------------------
-- config.system_settings  (Phase 13 "System Parameters" screen; seeded in V6)
-- ---------------------------------------------------------------------------
CREATE TABLE config.system_settings (
    key         TEXT PRIMARY KEY,
    value       TEXT NOT NULL,
    description TEXT,
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TRIGGER trg_system_settings_updated_at
    BEFORE UPDATE ON config.system_settings
    FOR EACH ROW EXECUTE FUNCTION config.set_updated_at();

-- =============================================================================
-- org.*  (Reference Data module — Phase 5). Created before identity.* because
-- identity.staff_profiles references org.departments.
-- =============================================================================

CREATE TABLE org.departments (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code        VARCHAR(30) NOT NULL UNIQUE,
    name        TEXT NOT NULL,
    description TEXT,
    archived    BOOLEAN NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TRIGGER trg_departments_updated_at
    BEFORE UPDATE ON org.departments FOR EACH ROW EXECUTE FUNCTION config.set_updated_at();

CREATE TABLE org.districts (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code       VARCHAR(30) NOT NULL UNIQUE,
    name       TEXT NOT NULL,
    boundary   GEOMETRY(MultiPolygon, 4326),  -- consumed by the gis module (Phase 7)
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TRIGGER trg_districts_updated_at
    BEFORE UPDATE ON org.districts FOR EACH ROW EXECUTE FUNCTION config.set_updated_at();
CREATE INDEX ix_districts_boundary ON org.districts USING gist (boundary);

CREATE TABLE org.categories (
    id                     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code                   VARCHAR(40) NOT NULL UNIQUE,
    default_department_id  UUID REFERENCES org.departments(id),
    requires_geolocation   BOOLEAN NOT NULL DEFAULT TRUE,
    archived               BOOLEAN NOT NULL DEFAULT FALSE,
    created_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at             TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TRIGGER trg_categories_updated_at
    BEFORE UPDATE ON org.categories FOR EACH ROW EXECUTE FUNCTION config.set_updated_at();

-- BR: a category needs all 3 language translations before it can be published/used —
-- enforced in the application layer (referencedata module); this table just stores them.
CREATE TABLE org.category_translations (
    category_id UUID NOT NULL REFERENCES org.categories(id) ON DELETE CASCADE,
    language    VARCHAR(2) NOT NULL CHECK (language IN ('kk', 'ru', 'en')),
    name        TEXT NOT NULL,
    description TEXT,
    PRIMARY KEY (category_id, language)
);

CREATE TABLE org.sla_policies (
    id                     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    category_id            UUID REFERENCES org.categories(id),
    department_id          UUID REFERENCES org.departments(id),
    resolution_hours       INT NOT NULL CHECK (resolution_hours > 0),
    warning_threshold_pct  INT NOT NULL DEFAULT 80 CHECK (warning_threshold_pct BETWEEN 1 AND 100),
    created_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (category_id IS NOT NULL OR department_id IS NOT NULL)
);
CREATE TRIGGER trg_sla_policies_updated_at
    BEFORE UPDATE ON org.sla_policies FOR EACH ROW EXECUTE FUNCTION config.set_updated_at();

CREATE TABLE org.services (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    department_id     UUID NOT NULL REFERENCES org.departments(id),
    code              VARCHAR(40) NOT NULL UNIQUE,
    name              TEXT NOT NULL,
    duration_minutes  INT NOT NULL CHECK (duration_minutes > 0),
    archived          BOOLEAN NOT NULL DEFAULT FALSE,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TRIGGER trg_services_updated_at
    BEFORE UPDATE ON org.services FOR EACH ROW EXECUTE FUNCTION config.set_updated_at();

-- =============================================================================
-- identity.*  (Phase 3 Authentication + Phase 4 User Management)
-- =============================================================================

CREATE TABLE identity.users (
    id                      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    -- TEXT + a plain UNIQUE constraint, not CITEXT: case-insensitivity is instead
    -- handled once, consistently, in application code (every lookup/registration path
    -- normalizes to lower(email) before touching the DB — see auth.application.
    -- LoginUseCase / RegisterCitizenUseCase). This keeps the identity.users.email column
    -- a plain JDBC VARCHAR-compatible type, which the User JPA entity (a String field)
    -- maps to cleanly under Hibernate's strict ddl-auto=validate; CITEXT reports a
    -- non-VARCHAR JDBC type via the PG driver and would fail that validation.
    email                   TEXT NOT NULL UNIQUE,
    phone                   VARCHAR(20) UNIQUE,
    password_hash           TEXT NOT NULL,
    user_type               VARCHAR(10) NOT NULL CHECK (user_type IN ('STAFF', 'CITIZEN')),
    role                    VARCHAR(30) NOT NULL CHECK (role IN (
                                'CITIZEN', 'DEPARTMENT_STAFF', 'DEPARTMENT_HEAD', 'CITY_EXECUTIVE',
                                'SYSTEM_ADMINISTRATOR', 'GIS_ANALYST', 'KNOWLEDGE_CURATOR')),
    status                  VARCHAR(20) NOT NULL DEFAULT 'PENDING_ACTIVATION'
                                CHECK (status IN ('PENDING_ACTIVATION', 'ACTIVE', 'INACTIVE')),
    mfa_enabled             BOOLEAN NOT NULL DEFAULT FALSE,
    mfa_secret              TEXT,
    failed_login_attempts   INT NOT NULL DEFAULT 0,
    locked_until            TIMESTAMPTZ,
    preferred_language      VARCHAR(2) NOT NULL DEFAULT 'kk' CHECK (preferred_language IN ('kk', 'ru', 'en')),
    created_at              TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TRIGGER trg_users_updated_at
    BEFORE UPDATE ON identity.users FOR EACH ROW EXECUTE FUNCTION config.set_updated_at();

CREATE TABLE identity.citizens (
    user_id       UUID PRIMARY KEY REFERENCES identity.users(id) ON DELETE CASCADE,
    full_name     TEXT,
    notify_email  BOOLEAN NOT NULL DEFAULT TRUE,
    notify_sms    BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE identity.staff_profiles (
    user_id        UUID PRIMARY KEY REFERENCES identity.users(id) ON DELETE CASCADE,
    full_name      TEXT NOT NULL,
    department_id  UUID REFERENCES org.departments(id),
    position       TEXT,
    invited_by     UUID REFERENCES identity.users(id)
);
CREATE INDEX ix_staff_profiles_department ON identity.staff_profiles(department_id);

CREATE TABLE identity.sessions (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID NOT NULL REFERENCES identity.users(id) ON DELETE CASCADE,
    refresh_token_hash  TEXT NOT NULL UNIQUE,
    issued_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at          TIMESTAMPTZ NOT NULL,
    revoked_at          TIMESTAMPTZ,
    -- VARCHAR, not INET: kept as a plain string so the identity.auth.infrastructure.UserSession
    -- JPA entity can map it as a normal Java String field under Hibernate's strict
    -- ddl-auto=validate — native INET reports a non-VARCHAR JDBC type via the PG driver
    -- and would fail schema validation against a String-typed field.
    ip_address          VARCHAR(45),
    user_agent          TEXT
);
CREATE INDEX ix_sessions_user_active ON identity.sessions(user_id) WHERE revoked_at IS NULL;

CREATE TABLE identity.password_reset_tokens (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID NOT NULL REFERENCES identity.users(id) ON DELETE CASCADE,
    token_hash  TEXT NOT NULL UNIQUE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at  TIMESTAMPTZ NOT NULL,
    used_at     TIMESTAMPTZ
);

-- Descriptive role/permission catalog for the Phase 13 admin UI. The 7 core roles
-- above are still enforced via the CHECK constraint + the shared.security.Role Java
-- enum (so every @PreAuthorize("hasRole(...)") in the codebase refers to a fixed,
-- reviewable set) — this catalog covers BR-USR "supplementary permission" grants,
-- which ARE fully dynamic and require no redeploy (SR-RBAC-03).
CREATE TABLE identity.roles (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code        VARCHAR(30) NOT NULL UNIQUE,
    name        TEXT NOT NULL,
    description TEXT
);

CREATE TABLE identity.permissions (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code        VARCHAR(60) NOT NULL UNIQUE,
    description TEXT
);

CREATE TABLE identity.role_permissions (
    role_id        UUID NOT NULL REFERENCES identity.roles(id) ON DELETE CASCADE,
    permission_id  UUID NOT NULL REFERENCES identity.permissions(id) ON DELETE CASCADE,
    PRIMARY KEY (role_id, permission_id)
);

CREATE TABLE identity.user_supplementary_permissions (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id        UUID NOT NULL REFERENCES identity.users(id) ON DELETE CASCADE,
    permission_id  UUID NOT NULL REFERENCES identity.permissions(id) ON DELETE CASCADE,
    granted_by     UUID REFERENCES identity.users(id),
    granted_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (user_id, permission_id)
);

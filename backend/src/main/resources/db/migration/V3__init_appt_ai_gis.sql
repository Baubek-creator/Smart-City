-- =============================================================================
-- V3: appt.* (Phase 10), gis.* (Phase 7), ai.* (Phase 8) schemas
-- =============================================================================

-- ---------------------------------------------------------------------------
-- appt.*
-- ---------------------------------------------------------------------------

CREATE TABLE appt.time_slots (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    service_id    UUID NOT NULL REFERENCES org.services(id),
    staff_id      UUID REFERENCES identity.users(id),
    starts_at     TIMESTAMPTZ NOT NULL,
    ends_at       TIMESTAMPTZ NOT NULL CHECK (ends_at > starts_at),
    capacity      INT NOT NULL DEFAULT 1 CHECK (capacity > 0),
    booked_count  INT NOT NULL DEFAULT 0 CHECK (booked_count >= 0 AND booked_count <= capacity),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    -- Authoritative concurrency guard (roadmap Phase 10, backend task 1): two
    -- overlapping slots for the same staff member can never both exist, so a
    -- double-booking race is rejected by Postgres itself, not just application logic.
    EXCLUDE USING gist (staff_id WITH =, tstzrange(starts_at, ends_at) WITH &&)
        WHERE (staff_id IS NOT NULL)
);
CREATE INDEX ix_time_slots_service_starts ON appt.time_slots(service_id, starts_at);

CREATE TABLE appt.appointments (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    citizen_id     UUID NOT NULL REFERENCES identity.users(id),
    time_slot_id   UUID NOT NULL REFERENCES appt.time_slots(id),
    reference_code VARCHAR(20) NOT NULL UNIQUE DEFAULT config.generate_reference_code('APT'),
    status         VARCHAR(20) NOT NULL DEFAULT 'BOOKED' CHECK (status IN (
                       'BOOKED', 'CHECKED_IN', 'COMPLETED', 'CANCELLED', 'NO_SHOW')),
    booked_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    cancelled_at   TIMESTAMPTZ,
    checked_in_at  TIMESTAMPTZ
);
CREATE INDEX ix_appointments_citizen_active ON appt.appointments(citizen_id)
    WHERE status IN ('BOOKED', 'CHECKED_IN');

-- BR-APT-02: max 3 simultaneously-active appointments per citizen.
CREATE OR REPLACE FUNCTION appt.enforce_active_appointment_cap()
RETURNS TRIGGER AS $$
DECLARE
    active_count INT;
BEGIN
    SELECT count(*) INTO active_count
    FROM appt.appointments
    WHERE citizen_id = NEW.citizen_id AND status IN ('BOOKED', 'CHECKED_IN');

    IF active_count >= 3 THEN
        RAISE EXCEPTION 'Citizen % already has the maximum of 3 active appointments', NEW.citizen_id
            USING ERRCODE = 'check_violation';
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_appointments_enforce_cap
    BEFORE INSERT ON appt.appointments
    FOR EACH ROW EXECUTE FUNCTION appt.enforce_active_appointment_cap();

-- Keep time_slots.booked_count in sync so capacity checks (and the UI's "N seats left")
-- never need an expensive COUNT(*) join at read time.
CREATE OR REPLACE FUNCTION appt.adjust_slot_booked_count()
RETURNS TRIGGER AS $$
BEGIN
    IF TG_OP = 'INSERT' THEN
        UPDATE appt.time_slots SET booked_count = booked_count + 1 WHERE id = NEW.time_slot_id;
        RETURN NEW;
    ELSIF TG_OP = 'UPDATE' THEN
        IF OLD.status IN ('BOOKED', 'CHECKED_IN') AND NEW.status NOT IN ('BOOKED', 'CHECKED_IN') THEN
            UPDATE appt.time_slots SET booked_count = booked_count - 1 WHERE id = NEW.time_slot_id;
        ELSIF OLD.status NOT IN ('BOOKED', 'CHECKED_IN') AND NEW.status IN ('BOOKED', 'CHECKED_IN') THEN
            UPDATE appt.time_slots SET booked_count = booked_count + 1 WHERE id = NEW.time_slot_id;
        END IF;
        RETURN NEW;
    ELSIF TG_OP = 'DELETE' THEN
        UPDATE appt.time_slots SET booked_count = booked_count - 1 WHERE id = OLD.time_slot_id;
        RETURN OLD;
    END IF;
    RETURN NULL;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_appointments_adjust_slot_insert
    AFTER INSERT ON appt.appointments
    FOR EACH ROW EXECUTE FUNCTION appt.adjust_slot_booked_count();
CREATE TRIGGER trg_appointments_adjust_slot_update
    AFTER UPDATE OF status ON appt.appointments
    FOR EACH ROW EXECUTE FUNCTION appt.adjust_slot_booked_count();
CREATE TRIGGER trg_appointments_adjust_slot_delete
    AFTER DELETE ON appt.appointments
    FOR EACH ROW EXECUTE FUNCTION appt.adjust_slot_booked_count();

-- ---------------------------------------------------------------------------
-- gis.*
-- ---------------------------------------------------------------------------

CREATE TABLE gis.layers (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name               TEXT NOT NULL,
    description        TEXT,
    active_version_id  UUID,  -- FK added below, after gis.layer_versions exists (forward reference)
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TRIGGER trg_gis_layers_updated_at
    BEFORE UPDATE ON gis.layers FOR EACH ROW EXECUTE FUNCTION config.set_updated_at();

CREATE TABLE gis.layer_versions (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    layer_id       UUID NOT NULL REFERENCES gis.layers(id) ON DELETE CASCADE,
    version_number INT NOT NULL,
    geo_data       JSONB NOT NULL,  -- GeoJSON payload for this version
    validated      BOOLEAN NOT NULL DEFAULT FALSE,
    uploaded_by    UUID REFERENCES identity.users(id),
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (layer_id, version_number)
);

ALTER TABLE gis.layers
    ADD CONSTRAINT fk_layers_active_version FOREIGN KEY (active_version_id)
        REFERENCES gis.layer_versions(id);

CREATE TABLE gis.layer_permissions (
    id        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    layer_id  UUID NOT NULL REFERENCES gis.layers(id) ON DELETE CASCADE,
    role      VARCHAR(30) NOT NULL,
    can_view  BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE (layer_id, role)
);

-- ---------------------------------------------------------------------------
-- ai.*
-- ---------------------------------------------------------------------------

CREATE TABLE ai.kb_articles (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    slug          VARCHAR(100) NOT NULL UNIQUE,
    status        VARCHAR(20) NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT', 'REVIEWED', 'PUBLISHED')),
    sensitive     BOOLEAN NOT NULL DEFAULT FALSE,
    created_by    UUID REFERENCES identity.users(id),
    reviewed_by   UUID REFERENCES identity.users(id),
    published_at  TIMESTAMPTZ,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    -- BR-AI-06: a sensitive article's reviewer must differ from its author.
    CHECK (reviewed_by IS NULL OR reviewed_by <> created_by)
);
CREATE TRIGGER trg_kb_articles_updated_at
    BEFORE UPDATE ON ai.kb_articles FOR EACH ROW EXECUTE FUNCTION config.set_updated_at();

CREATE TABLE ai.kb_article_translations (
    article_id  UUID NOT NULL REFERENCES ai.kb_articles(id) ON DELETE CASCADE,
    language    VARCHAR(2) NOT NULL CHECK (language IN ('kk', 'ru', 'en')),
    title       TEXT NOT NULL,
    body        TEXT NOT NULL,
    PRIMARY KEY (article_id, language)
);

-- pgvector column: 1536 dimensions matches OpenAI text-embedding-3-small (the default
-- configured in application.yml — app.ai.embedding-model). If the embedding model
-- changes to a different dimensionality, this column (and any stored vectors) must be
-- migrated together with that config change.
CREATE TABLE ai.kb_article_embeddings (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    article_id  UUID NOT NULL REFERENCES ai.kb_articles(id) ON DELETE CASCADE,
    language    VARCHAR(2) NOT NULL CHECK (language IN ('kk', 'ru', 'en')),
    chunk_index INT NOT NULL,
    chunk_text  TEXT NOT NULL,
    embedding   vector(1536) NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (article_id, language, chunk_index)
);
-- Approximate nearest-neighbor index for cosine-distance retrieval (the `<=>` operator
-- used by ai.PgVectorRetrievalAdapter, Phase 8). IVFFlat needs at least a few thousand
-- rows to be worth it in production; harmless and instant to create on an empty table.
CREATE INDEX ix_kb_article_embeddings_cosine ON ai.kb_article_embeddings
    USING ivfflat (embedding vector_cosine_ops) WITH (lists = 100);

CREATE TABLE ai.conversation_sessions (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    citizen_id  UUID REFERENCES identity.users(id),  -- NULL for anonymous chat
    pseudonym   VARCHAR(40) NOT NULL,                 -- BR-AI-04: pseudonymized reference, never raw PII
    language    VARCHAR(2) NOT NULL DEFAULT 'kk' CHECK (language IN ('kk', 'ru', 'en')),
    escalated   BOOLEAN NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Monthly-partitioned per roadmap Phase 2 (simplified: no pg_partman; a Spring
-- @Scheduled job creates next month's partition — see ai.PartitionMaintenanceJob, Phase 8).
CREATE TABLE ai.conversation_messages (
    id          UUID NOT NULL DEFAULT gen_random_uuid(),
    session_id  UUID NOT NULL REFERENCES ai.conversation_sessions(id) ON DELETE CASCADE,
    role        VARCHAR(10) NOT NULL CHECK (role IN ('USER', 'ASSISTANT')),
    content     TEXT NOT NULL,
    confidence  NUMERIC(4, 3),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (id, created_at)
) PARTITION BY RANGE (created_at);

CREATE TABLE ai.conversation_messages_default PARTITION OF ai.conversation_messages DEFAULT;

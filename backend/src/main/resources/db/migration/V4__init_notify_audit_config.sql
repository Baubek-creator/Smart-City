-- =============================================================================
-- V4: notify.* (Phase 12), audit.* (Phase 13), and the least-privilege runtime
-- role for the security posture described in roadmap Phase 2's Security Considerations.
-- =============================================================================

-- ---------------------------------------------------------------------------
-- notify.*
-- ---------------------------------------------------------------------------

CREATE TABLE notify.templates (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code        VARCHAR(60) NOT NULL,
    channel     VARCHAR(10) NOT NULL CHECK (channel IN ('EMAIL', 'SMS')),
    language    VARCHAR(2) NOT NULL CHECK (language IN ('kk', 'ru', 'en')),
    subject     TEXT,
    body        TEXT NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (code, channel, language)
);
CREATE TRIGGER trg_notify_templates_updated_at
    BEFORE UPDATE ON notify.templates FOR EACH ROW EXECUTE FUNCTION config.set_updated_at();

-- Monthly-partitioned (roadmap Phase 2, backend task 5 — simplified partitioning,
-- @Scheduled maintenance job creates future partitions instead of pg_partman).
CREATE TABLE notify.notifications (
    id                  UUID NOT NULL DEFAULT gen_random_uuid(),
    recipient_user_id   UUID REFERENCES identity.users(id),
    channel             VARCHAR(10) NOT NULL CHECK (channel IN ('EMAIL', 'SMS')),
    template_code       VARCHAR(60) NOT NULL,
    status              VARCHAR(15) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'SENT', 'FAILED')),
    attempt_count       INT NOT NULL DEFAULT 0,
    last_error          TEXT,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    sent_at             TIMESTAMPTZ,
    PRIMARY KEY (id, created_at)
) PARTITION BY RANGE (created_at);

CREATE TABLE notify.notifications_default PARTITION OF notify.notifications DEFAULT;
CREATE INDEX ix_notifications_status ON notify.notifications(status) WHERE status = 'FAILED';

-- ---------------------------------------------------------------------------
-- audit.*
-- ---------------------------------------------------------------------------

-- Monthly-partitioned; PRIMARY KEY must include the partition key (occurred_at) per
-- Postgres declarative partitioning rules.
CREATE TABLE audit.audit_log (
    id             UUID NOT NULL DEFAULT gen_random_uuid(),
    actor_user_id  UUID REFERENCES identity.users(id),
    action         VARCHAR(60) NOT NULL,
    target_type    VARCHAR(40) NOT NULL,
    target_id      UUID,
    details        TEXT,
    ip_address     VARCHAR(45),  -- see V1's identity.sessions.ip_address comment: VARCHAR, not INET
    occurred_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (id, occurred_at)
) PARTITION BY RANGE (occurred_at);

CREATE TABLE audit.audit_log_default PARTITION OF audit.audit_log DEFAULT;
CREATE INDEX ix_audit_log_actor ON audit.audit_log(actor_user_id, occurred_at DESC);
CREATE INDEX ix_audit_log_target ON audit.audit_log(target_type, target_id);

-- SR-AUD: the audit log is append-only. This trigger enforces immutability at the
-- database level — independent of, and in addition to, the role-level REVOKE below —
-- so even a bug that grants excess privilege to app_user still can't tamper with history.
CREATE OR REPLACE FUNCTION audit.prevent_mutation()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'audit.audit_log is append-only: % is not permitted', TG_OP
        USING ERRCODE = 'insufficient_privilege';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_audit_log_no_update
    BEFORE UPDATE ON audit.audit_log
    FOR EACH ROW EXECUTE FUNCTION audit.prevent_mutation();

CREATE TRIGGER trg_audit_log_no_delete
    BEFORE DELETE ON audit.audit_log
    FOR EACH ROW EXECUTE FUNCTION audit.prevent_mutation();

-- ---------------------------------------------------------------------------
-- Least-privilege runtime role (roadmap Phase 2, Security Considerations).
--
-- Scoped to the self-hosted Docker Compose target this roadmap actually deploys to
-- (a managed cloud Postgres would typically not grant CREATE ROLE to the app anyway;
-- there, this block would be run once by whoever provisions the instance instead).
--
-- The password is supplied via a Flyway placeholder (see backend/src/main/resources/
-- application.yml -> spring.flyway.placeholders.appPassword, sourced from the
-- DB_APP_PASSWORD environment variable) rather than hardcoded here.
-- ---------------------------------------------------------------------------

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'smart_shymkent_app') THEN
        CREATE ROLE smart_shymkent_app LOGIN PASSWORD '${appPassword}';
    END IF;
END
$$;

GRANT USAGE ON SCHEMA identity, org, complaint, task, appt, gis, ai, notify, audit, config
    TO smart_shymkent_app;

GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA
    identity, org, complaint, task, appt, gis, ai, notify, config
    TO smart_shymkent_app;

-- audit.audit_log: INSERT + SELECT only. No UPDATE/DELETE grant at all — belt-and-braces
-- alongside the trigger above (roadmap Phase 2 Security Considerations, explicit ask).
GRANT SELECT, INSERT ON ALL TABLES IN SCHEMA audit TO smart_shymkent_app;

GRANT USAGE ON ALL SEQUENCES IN SCHEMA
    identity, org, complaint, task, appt, gis, ai, notify, audit, config
    TO smart_shymkent_app;

-- Ensure objects created by LATER migrations (still run as the migration/owner role)
-- automatically pick up the same grants, so nobody has to remember to re-grant.
ALTER DEFAULT PRIVILEGES IN SCHEMA identity, org, complaint, task, appt, gis, ai, notify, config
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO smart_shymkent_app;
ALTER DEFAULT PRIVILEGES IN SCHEMA audit
    GRANT SELECT, INSERT ON TABLES TO smart_shymkent_app;

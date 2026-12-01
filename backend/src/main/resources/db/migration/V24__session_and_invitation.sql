ALTER TABLE identity.sessions ADD COLUMN last_used_at TIMESTAMPTZ NOT NULL DEFAULT now();
ALTER TABLE identity.password_reset_tokens ADD COLUMN invitation BOOLEAN NOT NULL DEFAULT false;
-- Only the newest reset link of a person may be used from now on.
UPDATE identity.password_reset_tokens SET used_at = now() WHERE used_at IS NULL;
-- Access tokens of earlier versions carry no audience, so everyone signs in again.
UPDATE identity.sessions SET revoked_at = now() WHERE revoked_at IS NULL;
-- A refusal has no target object.
ALTER TABLE audit.audit_log ALTER COLUMN target_type TYPE VARCHAR(40);

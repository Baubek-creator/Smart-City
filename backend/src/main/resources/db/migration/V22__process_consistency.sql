-- Complaint/task consistency, per-category deadlines, booking rules, session rotation.

ALTER TABLE complaint.complaints
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN ai_urgency VARCHAR(10),
    ADD COLUMN ai_confidence DOUBLE PRECISION,
    ADD COLUMN ai_method VARCHAR(20),
    ADD COLUMN ai_rationale TEXT;
ALTER TABLE task.tasks ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

-- A task whose complaint ended before anyone was assigned is closed without an assignee.
DO $$
DECLARE c TEXT;
BEGIN
    SELECT conname INTO c FROM pg_constraint
    WHERE conrelid = 'task.tasks'::regclass AND contype = 'c'
      AND pg_get_constraintdef(oid) LIKE '%assignee_id IS NOT NULL%';
    IF c IS NOT NULL THEN EXECUTE format('ALTER TABLE task.tasks DROP CONSTRAINT %I', c); END IF;
END $$;
ALTER TABLE task.tasks ADD CONSTRAINT tasks_assignee_required
    CHECK (status IN ('UNASSIGNED', 'CLOSED') OR assignee_id IS NOT NULL);

UPDATE task.tasks t SET status = 'CLOSED'
FROM complaint.complaints c
WHERE c.id = t.complaint_id AND c.status IN ('RESOLVED', 'REJECTED', 'CLOSED')
  AND t.status NOT IN ('RESOLVED', 'CLOSED');

INSERT INTO org.sla_policies (category_id, resolution_hours)
SELECT c.id, 72 FROM org.categories c
WHERE c.code IN ('EDUCATION_SERVICES', 'OTHER')
  AND NOT EXISTS (SELECT 1 FROM org.sla_policies p WHERE p.category_id = c.id);

-- Open work gets the published deadline of its category instead of the flat 72 hours.
UPDATE task.tasks t SET sla_due_at = c.created_at + p.resolution_hours * INTERVAL '1 hour'
FROM complaint.complaints c JOIN org.sla_policies p ON p.category_id = c.category_id
WHERE c.id = t.complaint_id AND t.status NOT IN ('RESOLVED', 'CLOSED');

-- The attachment cap was a plain count: parallel uploads could all pass it.
CREATE OR REPLACE FUNCTION complaint.enforce_attachment_limit()
RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    PERFORM 1 FROM complaint.complaints WHERE id = NEW.complaint_id FOR NO KEY UPDATE;
    IF (SELECT count(*) FROM complaint.attachments WHERE complaint_id = NEW.complaint_id) >= 5 THEN
        RAISE EXCEPTION 'Attachment limit reached' USING ERRCODE = 'check_violation';
    END IF;
    RETURN NEW;
END $$;

-- Only upcoming bookings count towards the limit of three.
CREATE OR REPLACE FUNCTION appt.enforce_active_appointment_cap()
RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    PERFORM 1 FROM identity.users WHERE id = NEW.citizen_id FOR NO KEY UPDATE;
    IF (SELECT count(*) FROM appt.appointments a JOIN appt.time_slots s ON s.id = a.time_slot_id
        WHERE a.citizen_id = NEW.citizen_id AND a.status IN ('BOOKED', 'CHECKED_IN')
          AND s.ends_at > now()) >= 3 THEN
        RAISE EXCEPTION 'Active appointment limit reached' USING ERRCODE = 'check_violation';
    END IF;
    RETURN NEW;
END $$;

-- A seat is released only by cancellation; completed and missed visits keep it.
CREATE OR REPLACE FUNCTION appt.adjust_slot_booked_count()
RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'INSERT' THEN
        UPDATE appt.time_slots SET booked_count = booked_count + 1 WHERE id = NEW.time_slot_id;
        RETURN NEW;
    ELSIF TG_OP = 'UPDATE' THEN
        IF OLD.status <> 'CANCELLED' AND NEW.status = 'CANCELLED' THEN
            UPDATE appt.time_slots SET booked_count = greatest(booked_count - 1, 0) WHERE id = NEW.time_slot_id;
        ELSIF OLD.status = 'CANCELLED' AND NEW.status <> 'CANCELLED' THEN
            UPDATE appt.time_slots SET booked_count = booked_count + 1 WHERE id = NEW.time_slot_id;
        END IF;
        RETURN NEW;
    END IF;
    IF OLD.status <> 'CANCELLED' THEN
        UPDATE appt.time_slots SET booked_count = greatest(booked_count - 1, 0) WHERE id = OLD.time_slot_id;
    END IF;
    RETURN OLD;
END $$;

UPDATE appt.appointments a SET status = 'CANCELLED', cancelled_at = now()
WHERE a.status IN ('BOOKED', 'CHECKED_IN') AND EXISTS (
    SELECT 1 FROM appt.appointments b WHERE b.citizen_id = a.citizen_id AND b.time_slot_id = a.time_slot_id
      AND b.status IN ('BOOKED', 'CHECKED_IN') AND (b.booked_at, b.id) < (a.booked_at, a.id));
UPDATE appt.time_slots s SET booked_count = least(s.capacity, (SELECT count(*) FROM appt.appointments a
    WHERE a.time_slot_id = s.id AND a.status <> 'CANCELLED'));
CREATE UNIQUE INDEX ux_appointments_citizen_slot ON appt.appointments (citizen_id, time_slot_id)
    WHERE status IN ('BOOKED', 'CHECKED_IN');

-- Refresh rotation keeps the session row, so other tabs stay signed in.
CREATE TABLE identity.rotated_refresh_tokens (
    token_hash TEXT PRIMARY KEY,
    session_id UUID NOT NULL REFERENCES identity.sessions(id) ON DELETE CASCADE,
    rotated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_rotated_refresh_tokens_age ON identity.rotated_refresh_tokens (rotated_at);
GRANT SELECT, INSERT, UPDATE, DELETE ON identity.rotated_refresh_tokens TO smart_shymkent_app;
ALTER TABLE identity.users ADD COLUMN last_totp_step BIGINT;

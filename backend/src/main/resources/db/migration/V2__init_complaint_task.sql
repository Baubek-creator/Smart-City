-- =============================================================================
-- V2: complaint.* (Phase 6) and task.* (Phase 9) schemas
-- =============================================================================

CREATE TABLE complaint.complaints (
    id                        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reference_number          VARCHAR(20) NOT NULL UNIQUE DEFAULT config.generate_reference_code('CMP'),
    citizen_id                UUID REFERENCES identity.users(id),              -- NULL for anonymous submissions
    anonymous_tracking_token  TEXT UNIQUE,                                     -- set when citizen_id IS NULL (BR-CMP-08)
    category_id               UUID NOT NULL REFERENCES org.categories(id),
    department_id              UUID NOT NULL REFERENCES org.departments(id),
    district_id                UUID REFERENCES org.districts(id),
    title                      TEXT NOT NULL,
    description                TEXT NOT NULL,
    status                     VARCHAR(20) NOT NULL DEFAULT 'SUBMITTED' CHECK (status IN (
                                   'SUBMITTED', 'UNDER_REVIEW', 'ASSIGNED', 'IN_PROGRESS',
                                   'RESOLVED', 'REJECTED', 'CLOSED')),
    geolocation                GEOGRAPHY(Point, 4326),
    address_text               TEXT,
    duplicate_of_id             UUID REFERENCES complaint.complaints(id),
    rating                      SMALLINT CHECK (rating BETWEEN 1 AND 5),
    rating_comment              TEXT,
    resolution_note             TEXT,
    sla_due_at                  TIMESTAMPTZ,
    created_at                  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at                  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (citizen_id IS NOT NULL OR anonymous_tracking_token IS NOT NULL),
    -- BR-CMP-05: rating only permitted once the complaint has actually been resolved.
    CHECK (rating IS NULL OR status IN ('RESOLVED', 'CLOSED'))
);
CREATE TRIGGER trg_complaints_updated_at
    BEFORE UPDATE ON complaint.complaints FOR EACH ROW EXECUTE FUNCTION config.set_updated_at();

CREATE TABLE complaint.attachments (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    complaint_id          UUID NOT NULL REFERENCES complaint.complaints(id) ON DELETE CASCADE,
    file_name             TEXT NOT NULL,
    content_type          VARCHAR(100) NOT NULL,
    size_bytes            BIGINT NOT NULL CHECK (size_bytes > 0),
    storage_key           TEXT NOT NULL,
    malware_scan_status   VARCHAR(10) NOT NULL DEFAULT 'PENDING'
                              CHECK (malware_scan_status IN ('PENDING', 'CLEAN', 'INFECTED')),
    uploaded_by           UUID REFERENCES identity.users(id),
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- BR-CMP-07: max 5 attachments per complaint — enforced with a trigger (not just app code)
-- so the invariant holds even if a future caller bypasses the FileStorage module's use case.
CREATE OR REPLACE FUNCTION complaint.enforce_attachment_limit()
RETURNS TRIGGER AS $$
DECLARE
    current_count INT;
BEGIN
    SELECT count(*) INTO current_count FROM complaint.attachments WHERE complaint_id = NEW.complaint_id;
    IF current_count >= 5 THEN
        RAISE EXCEPTION 'Complaint % already has the maximum of 5 attachments', NEW.complaint_id
            USING ERRCODE = 'check_violation';
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_attachments_enforce_limit
    BEFORE INSERT ON complaint.attachments
    FOR EACH ROW EXECUTE FUNCTION complaint.enforce_attachment_limit();

CREATE TABLE complaint.status_history (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    complaint_id  UUID NOT NULL REFERENCES complaint.complaints(id) ON DELETE CASCADE,
    from_status   VARCHAR(20),
    to_status     VARCHAR(20) NOT NULL,
    note          TEXT,
    changed_by    UUID REFERENCES identity.users(id),
    changed_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- =============================================================================
-- task.*  (Phase 9)
-- =============================================================================

CREATE TABLE task.tasks (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    -- UNIQUE here is what makes "exactly one task per complaint" idempotent even under
    -- duplicate in-process event delivery on retry (roadmap Phase 9, backend task 1).
    complaint_id   UUID UNIQUE REFERENCES complaint.complaints(id),
    title          TEXT NOT NULL,
    description    TEXT,
    status         VARCHAR(20) NOT NULL DEFAULT 'UNASSIGNED' CHECK (status IN (
                       'UNASSIGNED', 'ASSIGNED', 'IN_PROGRESS', 'BLOCKED', 'RESOLVED', 'CLOSED')),
    assignee_id    UUID REFERENCES identity.users(id),
    department_id  UUID NOT NULL REFERENCES org.departments(id),
    sla_due_at     TIMESTAMPTZ,
    sla_paused     BOOLEAN NOT NULL DEFAULT FALSE,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    -- resolution/closure requires a note recorded in status_history at the application
    -- layer; the DB only guarantees "closed tasks are never left without an assignee
    -- of record" here.
    CHECK (status = 'UNASSIGNED' OR assignee_id IS NOT NULL)
);
CREATE TRIGGER trg_tasks_updated_at
    BEFORE UPDATE ON task.tasks FOR EACH ROW EXECUTE FUNCTION config.set_updated_at();

CREATE TABLE task.status_history (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    task_id     UUID NOT NULL REFERENCES task.tasks(id) ON DELETE CASCADE,
    from_status VARCHAR(20),
    to_status   VARCHAR(20) NOT NULL,
    reason      TEXT,
    changed_by  UUID REFERENCES identity.users(id),
    changed_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE task.comments (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    task_id     UUID NOT NULL REFERENCES task.tasks(id) ON DELETE CASCADE,
    author_id   UUID REFERENCES identity.users(id),
    body        TEXT NOT NULL,
    is_internal BOOLEAN NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

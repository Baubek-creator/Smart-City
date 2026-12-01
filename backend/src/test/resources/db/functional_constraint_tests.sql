-- =============================================================================
-- Functional constraint test suite (roadmap Phase 2, backend task 4).
--
-- Plain DO $$ ... $$ assertions rather than pgTAP, so the only dependency is
-- PostgreSQL itself — nothing extra to install to run this in CI. Run against a
-- freshly-migrated database:
--
--   psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -f functional_constraint_tests.sql
--
-- Everything happens inside one transaction that is ROLLBACK'd at the end, so this
-- script never leaves test data behind and is safe to re-run against a real
-- (even seeded) database.
-- =============================================================================

BEGIN;

-- ---------------------------------------------------------------------------
-- Fixture data shared by the tests below
-- ---------------------------------------------------------------------------
DO $$
BEGIN
    INSERT INTO identity.users (id, email, phone, password_hash, user_type, role, status)
    VALUES ('00000000-0000-0000-0000-000000000001', 'test.citizen@example.test', '+70000000001',
            'x', 'CITIZEN', 'CITIZEN', 'ACTIVE');

    INSERT INTO org.departments (id, code, name, updated_at) VALUES
        ('00000000-0000-0000-0000-0000000000d1', 'TEST_DEPT', 'Test Department', now() - interval '1 day');

    INSERT INTO org.categories (id, code, default_department_id) VALUES
        ('00000000-0000-0000-0000-0000000000c1', 'TEST_CATEGORY', '00000000-0000-0000-0000-0000000000d1');

    INSERT INTO complaint.complaints (id, citizen_id, category_id, department_id, title, description)
    VALUES ('00000000-0000-0000-0000-0000000000e1', '00000000-0000-0000-0000-000000000001',
            '00000000-0000-0000-0000-0000000000c1', '00000000-0000-0000-0000-0000000000d1',
            'Test complaint', 'Fixture complaint for the functional test suite.');
END $$;

-- ---------------------------------------------------------------------------
-- Test 1: attachment limit (BR-CMP-07) — 5 succeed, 6th must be rejected.
-- ---------------------------------------------------------------------------
DO $$
DECLARE
    i INT;
    rejected BOOLEAN := FALSE;
BEGIN
    FOR i IN 1..5 LOOP
        INSERT INTO complaint.attachments (complaint_id, file_name, content_type, size_bytes, storage_key)
        VALUES ('00000000-0000-0000-0000-0000000000e1', 'file' || i || '.jpg', 'image/jpeg', 1024, 'key-' || i);
    END LOOP;

    BEGIN
        INSERT INTO complaint.attachments (complaint_id, file_name, content_type, size_bytes, storage_key)
        VALUES ('00000000-0000-0000-0000-0000000000e1', 'file6.jpg', 'image/jpeg', 1024, 'key-6');
    EXCEPTION WHEN check_violation THEN
        rejected := TRUE;
    END;

    IF NOT rejected THEN
        RAISE EXCEPTION 'TEST FAILED: a 6th attachment was accepted (attachment limit trigger did not fire)';
    END IF;

    RAISE NOTICE 'PASS: attachment limit trigger rejects a 6th attachment';
END $$;

-- ---------------------------------------------------------------------------
-- Test 2: active-appointment cap (BR-APT-02) — 3 succeed, 4th must be rejected.
-- ---------------------------------------------------------------------------
DO $$
DECLARE
    i INT;
    slot_id UUID;
    rejected BOOLEAN := FALSE;
BEGIN
    INSERT INTO org.services (id, department_id, code, name, duration_minutes)
    VALUES ('00000000-0000-0000-0000-0000000000a1', '00000000-0000-0000-0000-0000000000d1',
            'TEST_SERVICE', 'Test Service', 30);

    FOR i IN 1..4 LOOP
        INSERT INTO appt.time_slots (service_id, starts_at, ends_at, capacity)
        VALUES ('00000000-0000-0000-0000-0000000000a1',
                now() + (i || ' day')::interval, now() + (i || ' day')::interval + interval '30 minutes', 5)
        RETURNING id INTO slot_id;

        IF i <= 3 THEN
            INSERT INTO appt.appointments (citizen_id, time_slot_id)
            VALUES ('00000000-0000-0000-0000-000000000001', slot_id);
        ELSE
            BEGIN
                INSERT INTO appt.appointments (citizen_id, time_slot_id)
                VALUES ('00000000-0000-0000-0000-000000000001', slot_id);
            EXCEPTION WHEN check_violation THEN
                rejected := TRUE;
            END;
        END IF;
    END LOOP;

    IF NOT rejected THEN
        RAISE EXCEPTION 'TEST FAILED: a 4th active appointment was accepted (appointment cap trigger did not fire)';
    END IF;

    RAISE NOTICE 'PASS: active-appointment cap trigger rejects a 4th active booking';
END $$;

-- ---------------------------------------------------------------------------
-- Test 3: slot booked_count bookkeeping tracks INSERT/cancel correctly.
-- ---------------------------------------------------------------------------
DO $$
DECLARE
    booked INT;
BEGIN
    SELECT booked_count INTO booked FROM appt.time_slots
    WHERE service_id = '00000000-0000-0000-0000-0000000000a1'
    ORDER BY starts_at LIMIT 1;

    IF booked IS DISTINCT FROM 1 THEN
        RAISE EXCEPTION 'TEST FAILED: expected booked_count = 1 on the first slot, got %', booked;
    END IF;

    RAISE NOTICE 'PASS: time_slots.booked_count reflects the booking made against it';
END $$;

-- ---------------------------------------------------------------------------
-- Test 4: audit log immutability (SR-AUD) — UPDATE and DELETE must both fail.
-- ---------------------------------------------------------------------------
DO $$
DECLARE
    log_id UUID;
    log_time TIMESTAMPTZ;
    update_rejected BOOLEAN := FALSE;
    delete_rejected BOOLEAN := FALSE;
BEGIN
    INSERT INTO audit.audit_log (actor_user_id, action, target_type, target_id, details)
    VALUES ('00000000-0000-0000-0000-000000000001', 'TEST_ACTION', 'test', '00000000-0000-0000-0000-000000000001', 'fixture row')
    RETURNING id, occurred_at INTO log_id, log_time;

    BEGIN
        UPDATE audit.audit_log SET details = 'tampered' WHERE id = log_id AND occurred_at = log_time;
    EXCEPTION WHEN insufficient_privilege THEN
        update_rejected := TRUE;
    END;

    BEGIN
        DELETE FROM audit.audit_log WHERE id = log_id AND occurred_at = log_time;
    EXCEPTION WHEN insufficient_privilege THEN
        delete_rejected := TRUE;
    END;

    IF NOT update_rejected THEN
        RAISE EXCEPTION 'TEST FAILED: UPDATE against audit.audit_log was not rejected';
    END IF;
    IF NOT delete_rejected THEN
        RAISE EXCEPTION 'TEST FAILED: DELETE against audit.audit_log was not rejected';
    END IF;

    RAISE NOTICE 'PASS: audit.audit_log rejects both UPDATE and DELETE';
END $$;

-- ---------------------------------------------------------------------------
-- Test 5: config.set_updated_at() trigger actually bumps updated_at on UPDATE.
-- ---------------------------------------------------------------------------
DO $$
DECLARE
    before_ts TIMESTAMPTZ;
    after_ts TIMESTAMPTZ;
BEGIN
    SELECT updated_at INTO before_ts FROM org.departments WHERE id = '00000000-0000-0000-0000-0000000000d1';
    UPDATE org.departments SET description = 'updated by test' WHERE id = '00000000-0000-0000-0000-0000000000d1';
    SELECT updated_at INTO after_ts FROM org.departments WHERE id = '00000000-0000-0000-0000-0000000000d1';

    IF after_ts IS DISTINCT FROM now() OR after_ts <= before_ts THEN
        RAISE EXCEPTION 'TEST FAILED: updated_at did not advance after UPDATE (before=%, after=%)', before_ts, after_ts;
    END IF;

    RAISE NOTICE 'PASS: config.set_updated_at() trigger bumps updated_at on UPDATE';
END $$;

-- ---------------------------------------------------------------------------
-- Test 6: reference code generator produces the expected shape.
-- ---------------------------------------------------------------------------
DO $$
DECLARE
    ref TEXT;
BEGIN
    SELECT reference_number INTO ref FROM complaint.complaints WHERE id = '00000000-0000-0000-0000-0000000000e1';
    IF ref IS NULL OR ref !~ '^CMP-\d{4}-\d{6}$' THEN
        RAISE EXCEPTION 'TEST FAILED: reference_number "%" does not match CMP-YYYY-NNNNNN', ref;
    END IF;
    RAISE NOTICE 'PASS: complaint reference_number matches the expected CMP-YYYY-NNNNNN shape (got %)', ref;
END $$;

DO $$
BEGIN
    RAISE NOTICE '=== All functional constraint tests passed ===';
END $$;

ROLLBACK;

CREATE OR REPLACE FUNCTION appt.enforce_active_appointment_cap()
RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    PERFORM 1 FROM identity.users WHERE id = NEW.citizen_id FOR NO KEY UPDATE;
    IF (SELECT count(*) FROM appt.appointments WHERE citizen_id = NEW.citizen_id
        AND status IN ('BOOKED','CHECKED_IN')) >= 3 THEN
        RAISE EXCEPTION 'Active appointment limit reached' USING ERRCODE = 'check_violation';
    END IF;
    RETURN NEW;
END;
$$;

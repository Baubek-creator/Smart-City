-- =============================================================================
-- V6: config.system_settings defaults.
--
-- Every business rule below that names a concrete number (radius, window, thresholds)
-- is intentionally sourced from a config row rather than hardcoded in Java, so a
-- Department Head / System Administrator can tune it from the Phase 13 "System
-- Parameters" screen without a redeploy.
-- =============================================================================

INSERT INTO config.system_settings (key, value, description) VALUES
    ('complaint.duplicate_detection.radius_meters', '150',
        'Max distance between two complaints for them to be considered possible duplicates (DuplicateDetectionPolicy, Phase 6).'),
    ('complaint.duplicate_detection.window_hours', '72',
        'Max age difference between two complaints for duplicate detection to consider them (Phase 6).'),
    ('complaint.attachment.max_count', '5',
        'Informational mirror of the DB-enforced cap in complaint.enforce_attachment_limit() (BR-CMP-07).'),
    ('complaint.attachment.max_size_mb', '10',
        'Per-file upload size limit enforced by AttachmentPolicy (filestorage module, Phase 6).'),
    ('appointment.max_active_per_citizen', '3',
        'Informational mirror of the DB-enforced cap in appt.enforce_active_appointment_cap() (BR-APT-02).'),
    ('appointment.reschedule_penalty_free_window_hours', '2',
        'Reschedule/cancel more than this many hours before the slot incurs no penalty (Phase 10).'),
    ('appointment.no_show.grace_minutes', '15',
        'Minutes after the slot start before an unattended appointment may be marked NO_SHOW (Phase 10).'),
    ('auth.lockout.max_attempts', '5', 'BR-AUTH-03.'),
    ('auth.lockout.window_minutes', '15', 'BR-AUTH-03.'),
    ('auth.lockout.lockout_minutes', '30', 'BR-AUTH-03.'),
    ('ai.confidence.escalation_threshold', '0.55',
        'Below this retrieval/response confidence score, AskAssistantUseCase escalates to a human (BR-AI-02, Phase 8).'),
    ('notification.retry.max_attempts', '3', 'Phase 12 retry policy.'),
    ('task.sla.warning_threshold_pct', '80', 'Default SLA warning threshold; overridable per org.sla_policies row (Phase 9).')
ON CONFLICT (key) DO NOTHING;

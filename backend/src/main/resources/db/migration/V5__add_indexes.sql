-- =============================================================================
-- V5: performance indexes supporting the dashboard (Phase 11), GIS map (Phase 7),
-- task queues (Phase 9), and duplicate-detection (Phase 6) query patterns.
-- =============================================================================

-- complaint.* -----------------------------------------------------------------

-- Dashboard's single most important index: role-scoped, status-filtered, time-ordered
-- listing is exactly what GetScopedDashboardUseCase (Phase 11) and the staff Complaint
-- Queue (Phase 6) both query.
CREATE INDEX ix_complaints_dept_status_created
    ON complaint.complaints (department_id, status, created_at DESC);

CREATE INDEX ix_complaints_citizen ON complaint.complaints (citizen_id) WHERE citizen_id IS NOT NULL;
CREATE INDEX ix_complaints_category ON complaint.complaints (category_id);
CREATE INDEX ix_complaints_duplicate_of ON complaint.complaints (duplicate_of_id) WHERE duplicate_of_id IS NOT NULL;
CREATE INDEX ix_complaints_sla_due ON complaint.complaints (sla_due_at) WHERE status NOT IN ('RESOLVED', 'REJECTED', 'CLOSED');

-- GIS map + heatmap queries (Phase 7); GEOGRAPHY columns need a GIST index to be usable
-- with ST_DWithin / bounding-box queries at anything beyond toy data volumes.
CREATE INDEX ix_complaints_geolocation ON complaint.complaints USING gist (geolocation)
    WHERE geolocation IS NOT NULL;

-- Trigram index backing DuplicateDetectionPolicy's fuzzy text comparison (title/description
-- similarity within the configured radius/window from config.system_settings).
CREATE INDEX ix_complaints_description_trgm ON complaint.complaints USING gin (description gin_trgm_ops);

CREATE INDEX ix_complaint_status_history_complaint ON complaint.status_history (complaint_id, changed_at);
CREATE INDEX ix_complaint_attachments_complaint ON complaint.attachments (complaint_id);

-- task.* ------------------------------------------------------------------------

CREATE INDEX ix_tasks_assignee_status ON task.tasks (assignee_id, status) WHERE assignee_id IS NOT NULL;
CREATE INDEX ix_tasks_department_status ON task.tasks (department_id, status);
CREATE INDEX ix_tasks_sla_due ON task.tasks (sla_due_at) WHERE status NOT IN ('RESOLVED', 'CLOSED');
CREATE INDEX ix_tasks_unassigned ON task.tasks (department_id, created_at) WHERE status = 'UNASSIGNED';
CREATE INDEX ix_task_comments_task ON task.comments (task_id, created_at);

-- ai.* ----------------------------------------------------------------------------

-- Curator's "low-confidence topics" report (Phase 8) groups conversation messages by
-- recency and confidence.
CREATE INDEX ix_conversation_messages_session ON ai.conversation_messages (session_id, created_at);
CREATE INDEX ix_kb_article_translations_search ON ai.kb_article_translations USING gin (title gin_trgm_ops);

-- notify.* / audit.* ---------------------------------------------------------------

CREATE INDEX ix_notifications_recipient ON notify.notifications (recipient_user_id, created_at DESC);

-- identity.* ------------------------------------------------------------------------

CREATE INDEX ix_password_reset_tokens_user ON identity.password_reset_tokens (user_id) WHERE used_at IS NULL;

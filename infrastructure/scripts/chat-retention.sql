-- psql -X -v ON_ERROR_STOP=1 -v days=30 -f chat-retention.sql
-- Add -v apply=true only after the operator approves the retention period.
\if :{?apply}
\else
\set apply false
\endif
BEGIN;
CREATE TEMP TABLE retention_period(days integer NOT NULL CHECK (days >= 1)) ON COMMIT DROP;
INSERT INTO retention_period VALUES (:'days'::integer);
CREATE TEMP TABLE expired_sessions ON COMMIT DROP AS
SELECT s.id FROM ai.conversation_sessions s CROSS JOIN retention_period p
WHERE s.created_at < now() - p.days * interval '1 day'
  AND NOT EXISTS (SELECT 1 FROM ai.conversation_messages m
                  WHERE m.session_id = s.id AND m.created_at >= now() - p.days * interval '1 day')
ORDER BY s.created_at LIMIT 1000 FOR UPDATE OF s SKIP LOCKED;
SELECT count(*) AS eligible_in_batch FROM expired_sessions;
\if :apply
DELETE FROM ai.conversation_sessions WHERE id IN (SELECT id FROM expired_sessions);
COMMIT;
\else
ROLLBACK;
\endif

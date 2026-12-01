-- One escalation per overdue task. Existing tasks with no SLA receive a configurable-policy
-- migration baseline of 72 hours; departments should update to their contractual SLA.
UPDATE task.tasks SET sla_due_at = created_at + INTERVAL '72 hours'
WHERE sla_due_at IS NULL AND created_at IS NOT NULL;
CREATE TABLE task.sla_escalations (
  task_id UUID PRIMARY KEY REFERENCES task.tasks(id) ON DELETE CASCADE,
  escalated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  notified_at TIMESTAMPTZ
);
CREATE INDEX ix_sla_due ON task.tasks (sla_due_at)
WHERE sla_due_at IS NOT NULL AND sla_paused = false
 AND status NOT IN ('RESOLVED', 'CLOSED');

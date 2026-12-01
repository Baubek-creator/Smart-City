CREATE TABLE notify.sla_mail (
    task_id uuid REFERENCES task.tasks(id) ON DELETE CASCADE,
    user_id uuid REFERENCES identity.users(id) ON DELETE CASCADE,
    retry_at timestamptz NOT NULL DEFAULT now(),
    delivered_at timestamptz,
    PRIMARY KEY(task_id, user_id)
);
CREATE INDEX sla_mail_due ON notify.sla_mail(retry_at) WHERE delivered_at IS NULL;

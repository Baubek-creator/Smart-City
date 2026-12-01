CREATE TABLE notify.mail_outbox (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    recipient text NOT NULL,
    subject text NOT NULL,
    body text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    expires_at timestamptz NOT NULL,
    retry_at timestamptz NOT NULL DEFAULT now(),
    attempts integer NOT NULL DEFAULT 0
);
CREATE INDEX mail_outbox_due ON notify.mail_outbox(retry_at);
GRANT SELECT,INSERT,UPDATE,DELETE ON notify.mail_outbox TO smart_shymkent_app;

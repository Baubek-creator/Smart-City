CREATE TABLE config.request_budget (
    key text PRIMARY KEY,
    expires_at timestamptz NOT NULL,
    hits integer NOT NULL CHECK (hits > 0)
);
CREATE INDEX request_budget_expiry ON config.request_budget(expires_at);
GRANT SELECT, INSERT, UPDATE, DELETE ON config.request_budget TO smart_shymkent_app;

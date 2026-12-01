-- V8 created these schemas after V4's least-privilege grants.
GRANT USAGE ON SCHEMA fleet, opendata TO smart_shymkent_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA fleet TO smart_shymkent_app;
GRANT SELECT ON ALL TABLES IN SCHEMA opendata TO smart_shymkent_app;
GRANT USAGE ON ALL SEQUENCES IN SCHEMA fleet TO smart_shymkent_app;
ALTER DEFAULT PRIVILEGES IN SCHEMA fleet GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO smart_shymkent_app;
ALTER DEFAULT PRIVILEGES IN SCHEMA opendata GRANT SELECT ON TABLES TO smart_shymkent_app;
-- Rotate the app user's password when applying this migration to an old deployment.
ALTER ROLE smart_shymkent_app PASSWORD '${appPassword}';

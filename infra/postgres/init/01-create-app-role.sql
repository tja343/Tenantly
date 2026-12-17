-- Create a non-superuser runtime role for the Spring Boot application.
-- Why: Superusers and table owners bypass PostgreSQL Row-Level Security (RLS)
-- unless a dedicated NOBYPASSRLS role is used at runtime while Flyway runs as
-- the migration owner role.
DO
$$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'tenantly_app') THEN
        CREATE ROLE tenantly_app
            LOGIN
            PASSWORD 'tenantly_app_dev'
            NOSUPERUSER
            NOCREATEDB
            NOCREATEROLE
            NOBYPASSRLS;
    END IF;
END
$$;

GRANT CONNECT ON DATABASE tenantly TO tenantly_app;
GRANT USAGE ON SCHEMA public TO tenantly_app;
ALTER DEFAULT PRIVILEGES IN SCHEMA public
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO tenantly_app;
ALTER DEFAULT PRIVILEGES IN SCHEMA public
    GRANT USAGE, SELECT ON SEQUENCES TO tenantly_app;

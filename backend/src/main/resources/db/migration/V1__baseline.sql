-- V1: database hardening that every later migration relies on.
--
-- Runs as the schema owner (teamboard_owner). The runtime role (${app_role}) is
-- created outside Flyway (docker/postgres/init) because role creation needs
-- CREATEROLE, which the owner deliberately does not have.

-- Fail fast if the runtime role could silently defeat Row-Level Security.
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = '${app_role}') THEN
        RAISE EXCEPTION 'Runtime role "%" does not exist', '${app_role}';
    END IF;
    IF '${app_role}' = current_user THEN
        RAISE EXCEPTION 'Runtime role must not be the migration/owner role';
    END IF;
    IF EXISTS (SELECT 1 FROM pg_roles
               WHERE rolname = '${app_role}' AND (rolsuper OR rolbypassrls)) THEN
        RAISE EXCEPTION 'Runtime role "%" must be NOSUPERUSER and NOBYPASSRLS', '${app_role}';
    END IF;
END
$$;

-- Only the owner may create objects; the runtime role may only use them.
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
GRANT USAGE ON SCHEMA public TO ${app_role};

-- No blanket default privileges: each migration GRANTs exactly what the app needs
-- per table (e.g. the audit log will get INSERT/SELECT only).

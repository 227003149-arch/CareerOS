-- Dedicated new project only. No client-facing roles receive schema privileges.
CREATE SCHEMA IF NOT EXISTS extensions;
CREATE EXTENSION IF NOT EXISTS vector WITH SCHEMA extensions;
DO $setup$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_extension e JOIN pg_namespace n ON n.oid=e.extnamespace
                   WHERE e.extname='vector' AND n.nspname='extensions') THEN
        RAISE EXCEPTION 'Vector extension must be in extensions';
    END IF;
    IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname='careeros') THEN
        CREATE ROLE careeros LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION NOBYPASSRLS CONNECTION LIMIT 5;
    END IF;
    IF EXISTS (SELECT FROM pg_roles WHERE rolname='careeros' AND
              (rolsuper OR rolcreatedb OR rolcreaterole OR rolreplication OR rolbypassrls OR NOT rolcanlogin))
        OR EXISTS (SELECT FROM pg_auth_members WHERE member='careeros'::regrole) THEN
        RAISE EXCEPTION 'Unexpected application privileges';
    END IF;
END $setup$;
CREATE SCHEMA IF NOT EXISTS careeros;
REVOKE ALL ON SCHEMA careeros FROM PUBLIC;
GRANT USAGE, CREATE ON SCHEMA careeros TO careeros;
GRANT USAGE ON SCHEMA extensions TO careeros;
ALTER ROLE careeros SET search_path = careeros, extensions;

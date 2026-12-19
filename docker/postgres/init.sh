#!/bin/sh
set -eu
umask 027
key=/run/careeros-key/DB_PASSWORD
openssl rand -hex 32 | tr -d '\n' > "$key"
test "$(wc -c < "$key")" -eq 64
chmod 0440 "$key"

# Keep bootstrap credentials out of Compose, process arguments and SQL text.
psql -X -v ON_ERROR_STOP=1 --username postgres --dbname careeros <<'SQL'
CREATE EXTENSION IF NOT EXISTS vector;
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
CREATE ROLE careeros LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION;
DO $init$
BEGIN
    EXECUTE format('ALTER ROLE careeros PASSWORD %L',pg_read_file('/run/careeros-key/DB_PASSWORD'));
END
$init$;
GRANT USAGE, CREATE ON SCHEMA public TO careeros;
ALTER ROLE postgres PASSWORD NULL;
SQL

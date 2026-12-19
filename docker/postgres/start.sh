#!/bin/sh
set -eu
# Never initialize a new cluster against the key from a different one.
key=/run/careeros-key/DB_PASSWORD
if [ -s "$PGDATA/PG_VERSION" ]; then
    test -s "$key" || { echo "Missing paired database key volume." >&2; exit 1; }
else
    test ! -e "$key" || { echo "Database volume does not match the existing key volume." >&2; exit 1; }
    # Used only by initdb. init.sh disables password access for postgres.
    POSTGRES_PASSWORD=$(openssl rand -hex 32)
    export POSTGRES_PASSWORD
fi
exec docker-entrypoint.sh "$@"

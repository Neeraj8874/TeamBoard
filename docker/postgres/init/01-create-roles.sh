#!/usr/bin/env bash
# Runs once, on first start of an empty Postgres data volume (docker-entrypoint-initdb.d).
# Used by docker-compose AND by the Testcontainers support class, so tests run against
# exactly the role model production uses (ADR-0003):
#   postgres          bootstrap superuser, never used by the application
#   teamboard_owner   owns the database and schema, runs Flyway; not a superuser
#   teamboard_app     runtime login; owns nothing; NOBYPASSRLS so RLS always applies
set -euo pipefail

: "${POSTGRES_DB:?POSTGRES_DB is required}"
: "${TEAMBOARD_DB_OWNER_USER:?TEAMBOARD_DB_OWNER_USER is required}"
: "${TEAMBOARD_DB_OWNER_PASSWORD:?TEAMBOARD_DB_OWNER_PASSWORD is required}"
: "${TEAMBOARD_DB_APP_USER:?TEAMBOARD_DB_APP_USER is required}"
: "${TEAMBOARD_DB_APP_PASSWORD:?TEAMBOARD_DB_APP_PASSWORD is required}"

psql --set ON_ERROR_STOP=1 \
     --username "$POSTGRES_USER" \
     --dbname "$POSTGRES_DB" \
     --set db_name="$POSTGRES_DB" \
     --set owner_user="$TEAMBOARD_DB_OWNER_USER" \
     --set owner_password="$TEAMBOARD_DB_OWNER_PASSWORD" \
     --set app_user="$TEAMBOARD_DB_APP_USER" \
     --set app_password="$TEAMBOARD_DB_APP_PASSWORD" <<'SQL'
CREATE ROLE :"owner_user" LOGIN PASSWORD :'owner_password'
    NOSUPERUSER NOCREATEDB NOCREATEROLE NOBYPASSRLS;
CREATE ROLE :"app_user" LOGIN PASSWORD :'app_password'
    NOSUPERUSER NOCREATEDB NOCREATEROLE NOBYPASSRLS NOINHERIT;

ALTER DATABASE :"db_name" OWNER TO :"owner_user";
ALTER SCHEMA public OWNER TO :"owner_user";

REVOKE ALL ON DATABASE :"db_name" FROM PUBLIC;
GRANT CONNECT, TEMPORARY ON DATABASE :"db_name" TO :"owner_user";
GRANT CONNECT ON DATABASE :"db_name" TO :"app_user";
SQL

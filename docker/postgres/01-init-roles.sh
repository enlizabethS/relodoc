#!/usr/bin/env bash
set -euo pipefail

: "${POSTGRES_USER:?POSTGRES_USER is required}"
: "${POSTGRES_DB:?POSTGRES_DB is required}"
: "${DB_MIGRATION_USER:?DB_MIGRATION_USER is required}"
: "${DB_MIGRATION_PASSWORD:?DB_MIGRATION_PASSWORD is required}"
: "${DB_APP_USER:?DB_APP_USER is required}"
: "${DB_APP_PASSWORD:?DB_APP_PASSWORD is required}"

for role_name in "$POSTGRES_USER" "$DB_MIGRATION_USER" "$DB_APP_USER"; do
  if [[ ! "$role_name" =~ ^[a-z][a-z0-9_]{0,62}$ ]]; then
    printf '%s\n' 'Database role names must use 1-63 lowercase letters, digits or underscores and start with a letter.' >&2
    exit 1
  fi
done

if [[ "$POSTGRES_USER" == "$DB_MIGRATION_USER" || "$POSTGRES_USER" == "$DB_APP_USER" || "$DB_MIGRATION_USER" == "$DB_APP_USER" ]]; then
  printf '%s\n' 'Bootstrap, migration and application database roles must be different.' >&2
  exit 1
fi

psql \
  --username "$POSTGRES_USER" \
  --dbname "$POSTGRES_DB" \
  --set ON_ERROR_STOP=1 \
  --set "database_name=$POSTGRES_DB" \
  --set "migration_user=$DB_MIGRATION_USER" \
  --set "migration_password=$DB_MIGRATION_PASSWORD" \
  --set "app_user=$DB_APP_USER" \
  --set "app_password=$DB_APP_PASSWORD" <<'SQL'
BEGIN;

CREATE ROLE :"migration_user"
    LOGIN PASSWORD :'migration_password'
    NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION;

CREATE ROLE :"app_user"
    LOGIN PASSWORD :'app_password'
    NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION;

REVOKE ALL ON DATABASE :"database_name" FROM PUBLIC;
GRANT CONNECT ON DATABASE :"database_name" TO :"migration_user", :"app_user";

REVOKE ALL ON SCHEMA public FROM PUBLIC;
ALTER SCHEMA public OWNER TO :"migration_user";
GRANT USAGE ON SCHEMA public TO :"app_user";

ALTER DEFAULT PRIVILEGES FOR ROLE :"migration_user" IN SCHEMA public
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO :"app_user";

ALTER DEFAULT PRIVILEGES FOR ROLE :"migration_user" IN SCHEMA public
    GRANT USAGE, SELECT ON SEQUENCES TO :"app_user";

COMMIT;
SQL

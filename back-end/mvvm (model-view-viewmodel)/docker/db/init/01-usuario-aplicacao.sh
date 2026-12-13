#!/bin/sh
# Runs once, when the data volume is created. The tables belong to DB_USER, who runs the migrations;
# the application connects as DB_APP_USER, whose grants are given by the V2 migration.
set -eu

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
     -v usuario="$DB_APP_USER" -v senha="$DB_APP_PASSWORD" <<'SQL'
CREATE ROLE :"usuario" LOGIN PASSWORD :'senha';
GRANT CONNECT ON DATABASE plantao TO :"usuario";
SQL

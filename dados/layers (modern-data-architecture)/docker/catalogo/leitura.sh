#!/bin/sh
# The API only reads the metadata of the tables. DuckLake creates them later, as the user "lago".
set -eu
psql -v ON_ERROR_STOP=1 -v senha="$CATALOGO_CONSULTA_PASSWORD" -U "$POSTGRES_USER" -d "$POSTGRES_DB" <<'SQL'
CREATE ROLE consulta LOGIN PASSWORD :'senha';
ALTER DEFAULT PRIVILEGES FOR ROLE lago IN SCHEMA public GRANT SELECT ON TABLES TO consulta;
SQL

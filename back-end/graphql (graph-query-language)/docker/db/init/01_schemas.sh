#!/bin/sh
# A .sh file, and not .sql, so that it can read the passwords from the environment.
set -e
psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d garagem <<SQL
CREATE ROLE anuncios   LOGIN PASSWORD '${ANUNCIOS_DB_PASSWORD}';
CREATE ROLE vendedores LOGIN PASSWORD '${VENDEDORES_DB_PASSWORD}';
CREATE ROLE interacoes LOGIN PASSWORD '${INTERACOES_DB_PASSWORD}';
CREATE SCHEMA anuncios   AUTHORIZATION anuncios;
CREATE SCHEMA vendedores AUTHORIZATION vendedores;
CREATE SCHEMA interacoes AUTHORIZATION interacoes;
REVOKE ALL ON SCHEMA public FROM PUBLIC;
SQL

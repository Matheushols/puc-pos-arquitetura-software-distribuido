#!/bin/sh
# One database per domain, in a single PostgreSQL to save memory. The mesh only reads, with the user "leitura".
set -eu
psql -v ON_ERROR_STOP=1 -v senha="$ORIGENS_LEITURA_PASSWORD" -U "$POSTGRES_USER" -d postgres <<'SQL'
create role leitura login password :'senha';
alter role leitura set default_transaction_read_only = on;
SQL
for banco in beneficiarios rede autorizacoes contas financeiro; do
  psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d postgres -c "create database $banco"
  psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$banco" -c "alter default privileges in schema public grant select on tables to leitura"
done

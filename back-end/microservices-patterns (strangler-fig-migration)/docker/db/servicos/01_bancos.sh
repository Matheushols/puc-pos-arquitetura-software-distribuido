#!/bin/sh
# Section 10.1: one database and one user per service. Only Debezium connects to all of them, and each service
# grants it nothing but its own outbox (see the V1 migrations). Production would use one instance per service.
set -eu
psql -v ON_ERROR_STOP=1 -v senha="$DEBEZIUM_DB_PASSWORD" -U "$POSTGRES_USER" -d postgres <<'SQL'
CREATE USER debezium WITH REPLICATION PASSWORD :'senha';
SQL
criar() {
  psql -v ON_ERROR_STOP=1 -v servico="$1" -v senha="$2" -U "$POSTGRES_USER" -d postgres <<'SQL'
CREATE USER :"servico" PASSWORD :'senha';
CREATE DATABASE :"servico" OWNER :"servico";
REVOKE CONNECT ON DATABASE :"servico" FROM PUBLIC;
GRANT CONNECT ON DATABASE :"servico" TO debezium;
SQL
}
criar estoque    "$ESTOQUE_DB_PASSWORD"
criar pedidos    "$PEDIDOS_DB_PASSWORD"
criar pagamentos "$PAGAMENTOS_DB_PASSWORD"
criar descontos  "$DESCONTOS_DB_PASSWORD"
criar lojas      "$LOJAS_DB_PASSWORD"

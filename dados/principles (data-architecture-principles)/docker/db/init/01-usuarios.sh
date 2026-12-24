#!/bin/sh
# One login per service. Permissions come from the migrations. Runs only when the data volume is created.
set -eu

criar_usuario() {
  psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB" -v nome="$1" -v senha="$2" <<'SQL'
create role :"nome" login password :'senha';
SQL
}

criar_usuario coleta "$COLETA_DB_PASSWORD"
criar_usuario laboratorio "$LABORATORIO_DB_PASSWORD"
criar_usuario transformacao "$TRANSFORMACAO_DB_PASSWORD"
criar_usuario qualidade "$QUALIDADE_DB_PASSWORD"
criar_usuario pagamento "$PAGAMENTO_DB_PASSWORD"
criar_usuario catalogo "$CATALOGO_DB_PASSWORD"

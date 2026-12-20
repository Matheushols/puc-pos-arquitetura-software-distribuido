#!/bin/sh
# Section 20: Debezium reads only the captured tables, and not even the supplier column of "produto".
set -eu
psql -v ON_ERROR_STOP=1 -v senha="$DEBEZIUM_DB_PASSWORD" -U "$POSTGRES_USER" -d "$POSTGRES_DB" <<'SQL'
CREATE USER debezium WITH REPLICATION PASSWORD :'senha';
GRANT SELECT ON preco, estoque_loja TO debezium;
GRANT SELECT (cd_ean, ds_produto, ds_principio_ativo, ds_marca, ds_indicacao, tp_controle, fl_receita,
              fl_fracionado, qt_por_caixa) ON produto TO debezium;
CREATE PUBLICATION balcao_legado_pub FOR TABLE
    produto (cd_ean, ds_produto, ds_principio_ativo, ds_marca, ds_indicacao, tp_controle, fl_receita,
             fl_fracionado, qt_por_caixa),
    preco, estoque_loja;
SQL

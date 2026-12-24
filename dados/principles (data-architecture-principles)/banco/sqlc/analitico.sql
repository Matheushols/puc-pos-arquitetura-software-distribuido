-- The columns of the dbt models that pagamento reads. dbt creates the real tables: here they only let sqlc check the
-- queries and give the integration tests something to fill in.
create table analitico.fct_volume_mensal (
    produtor_id int     not null,
    mes         text    not null,
    litros      numeric not null
);

create table analitico.fct_qualidade_mensal (
    produtor_id    int     not null,
    mes            text    not null,
    gordura_media  numeric not null,
    proteina_media numeric not null,
    ccs_geometrica numeric not null,
    cbt_geometrica numeric not null
);

create table analitico.int_amostras_validadas (
    codigo_barras    text      not null,
    produtor_id      int       not null,
    contraprova_de   text,
    colhida_em       timestamp not null,
    temperatura_c    numeric   not null,
    analisada_em     date,
    gordura_pct      numeric,
    proteina_pct     numeric,
    ccs_mil          numeric,
    cbt_mil          numeric,
    situacao         text      not null,
    motivo_invalida  text,
    mes_referencia   text      not null,
    usada_no_calculo boolean   not null
);

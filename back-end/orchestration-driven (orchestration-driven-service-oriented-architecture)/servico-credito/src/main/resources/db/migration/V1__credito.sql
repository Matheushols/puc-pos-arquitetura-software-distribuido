-- Section 8.4: bureau queries, policy decisions and manual analyses. One row per request in each.
CREATE TABLE consulta_biro (
    id            uuid PRIMARY KEY,
    pedido_id     uuid        NOT NULL UNIQUE,
    cpf_hash      char(64)    NOT NULL,
    disponivel    boolean     NOT NULL,
    score         integer,
    restricao     boolean     NOT NULL,
    consultada_em timestamptz NOT NULL
);
CREATE INDEX consulta_biro_cpf ON consulta_biro (cpf_hash, consultada_em);

CREATE TABLE decisao_credito (
    id              uuid PRIMARY KEY,
    pedido_id       uuid          NOT NULL UNIQUE,
    resultado       varchar(10)   NOT NULL,
    taxa_mensal     numeric(6, 4),
    valor_maximo    numeric(12, 2),
    motivos         varchar(2000) NOT NULL,
    versao_politica varchar(20)   NOT NULL
);

CREATE TABLE analise_manual (
    id          uuid PRIMARY KEY,
    pedido_id   uuid           NOT NULL UNIQUE,
    cpf_hash    char(64)       NOT NULL,
    valor       numeric(12, 2) NOT NULL,
    renda       numeric(12, 2) NOT NULL,
    motivo      varchar(2000)  NOT NULL,
    status      varchar(10)    NOT NULL,
    analista    varchar(100),
    parecer     varchar(2000),
    aberta_em   timestamptz    NOT NULL,
    decidida_em timestamptz
);
CREATE INDEX analise_manual_status ON analise_manual (status, aberta_em);

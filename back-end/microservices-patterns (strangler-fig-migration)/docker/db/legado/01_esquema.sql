-- Section 2: the 12-year-old schema, reduced to the tables the migration touches. The names are the old ones on
-- purpose: only the "legado" package of each new service knows them (section 7.2).
CREATE EXTENSION pgcrypto;

CREATE TABLE loja (
    cd_loja  integer PRIMARY KEY,
    nm_loja  varchar(80)   NOT NULL,
    vl_lat   numeric(9, 6) NOT NULL,
    vl_lon   numeric(9, 6) NOT NULL
);

CREATE TABLE produto (
    cd_ean                varchar(14) PRIMARY KEY,
    ds_produto            varchar(120) NOT NULL,
    ds_principio_ativo    varchar(120),
    ds_marca              varchar(60),
    ds_indicacao          varchar(400),
    tp_controle           char(1) NOT NULL DEFAULT 'N',   -- N, A or C
    fl_receita            char(1) NOT NULL DEFAULT 'N',
    fl_fracionado         char(1) NOT NULL DEFAULT 'N',   -- S: stock counted in boxes
    qt_por_caixa          integer NOT NULL DEFAULT 1,
    cd_fornecedor_interno varchar(20)                     -- commercial data: never leaves through CDC
);

CREATE TABLE preco (
    cd_ean   varchar(14) PRIMARY KEY REFERENCES produto,
    vl_preco numeric(12, 4) NOT NULL
);

CREATE TABLE estoque_loja (
    cd_loja          integer        NOT NULL REFERENCES loja,
    cd_ean           varchar(14)    NOT NULL REFERENCES produto,
    qt_atual         numeric(12, 4) NOT NULL,
    qt_reservada_web numeric(12, 4) NOT NULL DEFAULT 0,
    PRIMARY KEY (cd_loja, cd_ean)
);

CREATE TABLE venda_pdv (
    cd_venda    bigserial PRIMARY KEY,
    cd_loja     integer        NOT NULL,
    cd_ean      varchar(14)    NOT NULL,
    qt_vendida  integer        NOT NULL,
    vl_total    numeric(12, 2) NOT NULL,
    nr_cpf      varchar(11),                              -- personal data: the table is not captured
    dt_venda    timestamptz    NOT NULL DEFAULT now()
);

CREATE TABLE pedido_web (
    cd_pedido   bigserial PRIMARY KEY,
    id_usuario  uuid           NOT NULL,
    cd_loja     integer        NOT NULL,
    cd_retirada varchar(6)     NOT NULL,
    vl_total    numeric(12, 2) NOT NULL,
    st_pedido   varchar(12)    NOT NULL,
    dt_pedido   timestamptz    NOT NULL DEFAULT now()
);

CREATE TABLE item_pedido_web (
    cd_pedido bigint      NOT NULL REFERENCES pedido_web,
    cd_ean    varchar(14) NOT NULL,
    qt_item   integer     NOT NULL,
    vl_unit   numeric(12, 2) NOT NULL,
    PRIMARY KEY (cd_pedido, cd_ean)
);

-- Pickups of the new services already written off from the physical stock (section 18.6).
CREATE TABLE retirada_app (
    id_pedido uuid PRIMARY KEY,
    cd_loja   integer     NOT NULL,
    dt_baixa  timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE usuario (
    id_usuario uuid PRIMARY KEY,
    nm_login   varchar(40) NOT NULL UNIQUE,
    ds_senha   varchar(80) NOT NULL,
    nm_usuario varchar(80) NOT NULL,
    tp_papel   varchar(12) NOT NULL,                      -- CLIENTE, BALCONISTA, FARMACEUTICO
    nr_cpf     varchar(11),
    cd_loja    integer REFERENCES loja,
    nr_crf     varchar(12)
);

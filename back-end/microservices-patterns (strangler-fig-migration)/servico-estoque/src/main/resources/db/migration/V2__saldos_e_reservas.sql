-- Read copies (section 10.2): the stores belong to Lojas, the units per box to the monolith.
CREATE TABLE loja (
    id        integer PRIMARY KEY,
    nome      varchar(80)   NOT NULL,
    latitude  numeric(9, 6) NOT NULL,
    longitude numeric(9, 6) NOT NULL
);

CREATE TABLE fracionamento (
    sku                varchar(14) PRIMARY KEY,
    unidades_por_caixa integer NOT NULL CHECK (unidades_por_caixa > 0),
    versao_cdc         bigint  NOT NULL
);

CREATE TABLE saldo_loja (
    sku              varchar(14)    NOT NULL,
    loja_id          integer        NOT NULL,
    qt_legado        numeric(12, 4) NOT NULL DEFAULT 0,   -- as the monolith counts it: units or boxes
    qt_web_legado    numeric(12, 4) NOT NULL DEFAULT 0,
    fisico           integer        NOT NULL DEFAULT 0,
    reservado_app    integer        NOT NULL DEFAULT 0 CHECK (reservado_app >= 0),
    reservado_legado integer        NOT NULL DEFAULT 0,
    seguranca        integer        NOT NULL DEFAULT 1,
    versao_cdc       bigint         NOT NULL DEFAULT 0,   -- position in the log of the last change applied
    versao           bigint         NOT NULL DEFAULT 0,   -- orders the updates of the read model
    atualizado_em    timestamptz    NOT NULL DEFAULT now(),
    PRIMARY KEY (sku, loja_id)
);
CREATE INDEX saldo_loja_atualizado_em ON saldo_loja (atualizado_em);

CREATE TABLE reserva (
    pedido_id       uuid        NOT NULL,
    sku             varchar(14) NOT NULL,
    loja_id         integer     NOT NULL,
    quantidade      integer     NOT NULL CHECK (quantidade > 0),
    status          varchar(10) NOT NULL CHECK (status IN ('ATIVA', 'BAIXADA', 'LIBERADA')),
    valida_ate      timestamptz,
    criada_em       timestamptz NOT NULL DEFAULT now(),
    saida_tentar_em timestamptz,                          -- set while the monolith still has to write it off
    saida_fisica_em timestamptz,
    PRIMARY KEY (pedido_id, sku)
);
CREATE INDEX reserva_ativa ON reserva (sku, loja_id) WHERE status = 'ATIVA';
CREATE INDEX reserva_sem_saida ON reserva (saida_tentar_em) WHERE saida_tentar_em IS NOT NULL;

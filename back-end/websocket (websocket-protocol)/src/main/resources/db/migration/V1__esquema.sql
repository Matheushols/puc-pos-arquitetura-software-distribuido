CREATE TABLE leilao (
    id                  uuid PRIMARY KEY,
    codigo              varchar(20)   NOT NULL UNIQUE,
    nome                varchar(120)  NOT NULL,
    inicio              timestamptz   NOT NULL,
    comissao_percentual numeric(5, 2) NOT NULL CHECK (comissao_percentual BETWEEN 0 AND 100),
    status              varchar(20)   NOT NULL
);

CREATE TABLE comprador (
    id                uuid PRIMARY KEY,
    usuario_keycloak  uuid UNIQUE,
    nome              varchar(120) NOT NULL,
    documento_cifrado varchar(200),
    cidade_uf         varchar(80)  NOT NULL
);

CREATE TABLE lote (
    id                  uuid PRIMARY KEY,
    leilao_id           uuid           NOT NULL REFERENCES leilao (id),
    numero              int            NOT NULL CHECK (numero > 0),
    descricao           varchar(200)   NOT NULL,
    quantidade_cabecas  int            NOT NULL CHECK (quantidade_cabecas > 0),
    lance_inicial       numeric(12, 2) NOT NULL CHECK (lance_inicial > 0),
    incremento          numeric(12, 2) NOT NULL CHECK (incremento > 0),
    duracao_ms          bigint         NOT NULL CHECK (duracao_ms > 0),
    valor_atual         numeric(12, 2),
    comprador_lider     uuid REFERENCES comprador (id),
    sequencia           bigint         NOT NULL DEFAULT 0,
    fim_previsto        timestamptz,
    restante_pausado_ms bigint,
    status              varchar(20)    NOT NULL,
    versao              bigint         NOT NULL DEFAULT 0,
    UNIQUE (leilao_id, numero),
    CHECK ((status = 'ABERTO') = (fim_previsto IS NOT NULL)),
    CHECK ((status = 'PAUSADO') = (restante_pausado_ms IS NOT NULL))
);

-- one lot on the floor at a time in each auction
CREATE UNIQUE INDEX lote_em_pregao ON lote (leilao_id) WHERE status IN ('ABERTO', 'PAUSADO');
-- the search for expired lots runs every 200 ms in every instance
CREATE INDEX lote_por_vencimento ON lote (fim_previsto) WHERE status = 'ABERTO';

CREATE TABLE habilitacao (
    comprador_id   uuid           NOT NULL REFERENCES comprador (id),
    leilao_id      uuid           NOT NULL REFERENCES leilao (id),
    limite_credito numeric(14, 2) NOT NULL DEFAULT 0,
    comprometido   numeric(14, 2) NOT NULL DEFAULT 0,
    status         varchar(20)    NOT NULL,
    aprovada_por   varchar(120),
    PRIMARY KEY (comprador_id, leilao_id)
);

-- every judged bid, refused ones included: it is the evidence when a sale is contested
CREATE TABLE lance (
    id               uuid PRIMARY KEY,
    lote_id          uuid           NOT NULL REFERENCES lote (id),
    comprador_id     uuid           NOT NULL REFERENCES comprador (id),
    id_cliente       varchar(64)    NOT NULL,
    valor_por_cabeca numeric(12, 2) NOT NULL,
    resultado        varchar(10)    NOT NULL,
    motivo_recusa    varchar(30),
    sequencia        bigint,
    seq_conhecida    bigint,
    recebido_em      timestamptz    NOT NULL,
    instancia        varchar(80)    NOT NULL,
    -- a bid is only ever sent again to its own lot, so an app may restart its counter in the next one
    UNIQUE (lote_id, comprador_id, id_cliente),
    CHECK ((resultado = 'ACEITO') = (sequencia IS NOT NULL)),
    CHECK ((resultado = 'RECUSADO') = (motivo_recusa IS NOT NULL))
);
CREATE INDEX lance_por_lote ON lance (lote_id, recebido_em);

CREATE TABLE evento_lote (
    lote_id          uuid        NOT NULL REFERENCES lote (id),
    sequencia        bigint      NOT NULL,
    tipo             varchar(20) NOT NULL,
    dados            jsonb       NOT NULL,
    destinatario     uuid,
    dados_reservados jsonb,
    instante         timestamptz NOT NULL,
    PRIMARY KEY (lote_id, sequencia)
);

CREATE TABLE arremate (
    lote_id          uuid PRIMARY KEY REFERENCES lote (id),
    comprador_id     uuid           NOT NULL REFERENCES comprador (id),
    valor_por_cabeca numeric(12, 2) NOT NULL,
    total_lote       numeric(14, 2) NOT NULL,
    comissao         numeric(14, 2) NOT NULL,
    arrematado_em    timestamptz    NOT NULL
);

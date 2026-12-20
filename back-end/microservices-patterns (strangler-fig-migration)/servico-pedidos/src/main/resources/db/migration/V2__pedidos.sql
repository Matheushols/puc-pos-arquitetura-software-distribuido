CREATE TABLE pedido (
    id                   uuid PRIMARY KEY,
    codigo_retirada      varchar(6)     NOT NULL,
    cliente_id           uuid,                             -- null once anonymized (section 20)
    chave_idempotencia   varchar(80),
    loja_id              integer        NOT NULL,
    total                numeric(12, 2) NOT NULL,
    valor_final          numeric(12, 2),
    desconto_pendente    boolean        NOT NULL,
    status               varchar(20)    NOT NULL,
    criado_em            timestamptz    NOT NULL,
    prazo_pronto         timestamptz,
    UNIQUE (cliente_id, chave_idempotencia)
);
CREATE INDEX pedido_do_cliente ON pedido (cliente_id, criado_em DESC);
-- The code identifies an order at the counter, so it only has to be unique among the ones still open.
CREATE UNIQUE INDEX pedido_codigo_aberto ON pedido (codigo_retirada)
    WHERE status NOT IN ('CONCLUIDO', 'CANCELADO', 'EXPIRADO');
CREATE INDEX pedido_criado ON pedido (criado_em) WHERE status = 'CRIADO';

CREATE TABLE item_pedido (
    pedido_id      uuid           NOT NULL REFERENCES pedido,
    sku            varchar(14)    NOT NULL,
    nome           varchar(120)   NOT NULL,
    quantidade     integer        NOT NULL CHECK (quantidade > 0),
    preco_unitario numeric(12, 2) NOT NULL,
    desconto       numeric(12, 2) NOT NULL,                -- per unit
    classe         varchar(20)    NOT NULL,
    removido       boolean        NOT NULL DEFAULT false,
    PRIMARY KEY (pedido_id, sku)
);

-- What the app shows the customer about the order, in sequence.
CREATE TABLE aviso (
    id        bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pedido_id uuid         NOT NULL REFERENCES pedido,
    texto     varchar(300) NOT NULL,
    instante  timestamptz  NOT NULL
);
CREATE INDEX aviso_do_pedido ON aviso (pedido_id, id);

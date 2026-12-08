CREATE TABLE loja_parceira (
    id                      UUID PRIMARY KEY,
    nome                    VARCHAR(120)  NOT NULL,
    percentual              NUMERIC(5, 2) NOT NULL CHECK (percentual > 0 AND percentual <= 100),
    teto                    NUMERIC(12, 2) NOT NULL CHECK (teto > 0),
    segredo_webhook_cifrado VARCHAR(255)  NOT NULL,
    ativa                   BOOLEAN       NOT NULL DEFAULT TRUE
);

CREATE TABLE compra (
    id                  UUID PRIMARY KEY,
    loja_id             UUID           NOT NULL REFERENCES loja_parceira (id),
    pedido_loja         VARCHAR(60)    NOT NULL,
    usuario_id          UUID           NOT NULL,
    valor               NUMERIC(12, 2) NOT NULL CHECK (valor > 0),
    status              VARCHAR(20)    NOT NULL,
    comprada_em         TIMESTAMPTZ    NOT NULL,
    decidida_em         TIMESTAMPTZ,
    motivo_cancelamento VARCHAR(255),
    correlacao_id       UUID           NOT NULL,
    versao              BIGINT         NOT NULL DEFAULT 0,
    -- RN01: the same notice sent again never creates a second purchase.
    CONSTRAINT uq_compra_loja_pedido UNIQUE (loja_id, pedido_loja)
);

CREATE INDEX ix_compra_usuario ON compra (usuario_id, comprada_em DESC);
-- RN03: the daily job looks for purchases still waiting for the store.
CREATE INDEX ix_compra_registradas ON compra (comprada_em) WHERE status = 'REGISTRADA';

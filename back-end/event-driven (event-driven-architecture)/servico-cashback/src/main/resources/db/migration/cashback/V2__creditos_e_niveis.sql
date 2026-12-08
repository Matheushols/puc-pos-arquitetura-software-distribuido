-- One credit per purchase, even if CompraRegistrada arrives twice (section 8.5).
CREATE TABLE credito_cashback (
    id                UUID PRIMARY KEY,
    compra_id         UUID           NOT NULL UNIQUE,
    usuario_id        UUID           NOT NULL,
    valor_compra      NUMERIC(12, 2) NOT NULL,
    percentual        NUMERIC(5, 2)  NOT NULL,
    teto              NUMERIC(12, 2) NOT NULL,
    multiplicador     NUMERIC(4, 2)  NOT NULL,
    valor             NUMERIC(12, 2) NOT NULL,
    status            VARCHAR(30)    NOT NULL,
    avaliacao         VARCHAR(20),
    compra_confirmada BOOLEAN        NOT NULL DEFAULT FALSE,
    criado_em         TIMESTAMPTZ    NOT NULL,
    atualizado_em     TIMESTAMPTZ    NOT NULL,
    versao            BIGINT         NOT NULL DEFAULT 0
);

CREATE INDEX ix_credito_usuario ON credito_cashback (usuario_id, criado_em DESC);

-- Section 7.4: the copy of each user's level, kept up to date by NivelAlterado.
CREATE TABLE nivel_local (
    usuario_id    UUID PRIMARY KEY,
    multiplicador NUMERIC(4, 2) NOT NULL,
    atualizado_em TIMESTAMPTZ   NOT NULL
);

-- Antifraude and Compras use different topics: an evaluation may arrive before the purchase it is about.
-- It waits here until CompraRegistrada creates the credit.
CREATE TABLE avaliacao_antecipada (
    compra_id        UUID PRIMARY KEY,
    resultado        VARCHAR(20),
    analise_aprovada BOOLEAN,
    recebida_em      TIMESTAMPTZ NOT NULL
);

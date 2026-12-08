-- One evaluation per registered purchase (RN08), and the manual review when it looked suspicious (RN09).
CREATE TABLE avaliacao (
    compra_id      UUID PRIMARY KEY,
    usuario_id     UUID           NOT NULL,
    valor          NUMERIC(12, 2) NOT NULL,
    comprada_em    TIMESTAMPTZ    NOT NULL,
    resultado      VARCHAR(20)    NOT NULL,
    regras         VARCHAR(255)   NOT NULL DEFAULT '',
    status_analise VARCHAR(20),
    analista       VARCHAR(80),
    avaliada_em    TIMESTAMPTZ    NOT NULL,
    decidida_em    TIMESTAMPTZ,
    -- The chain of the purchase, so the analyst's decision can be traced back to it.
    correlacao_id  UUID           NOT NULL,
    versao         BIGINT         NOT NULL DEFAULT 0
);

-- The database fallback of the sliding window (section 11.1) and the history of rules 2 and 3.
CREATE INDEX ix_avaliacao_usuario_compra ON avaliacao (usuario_id, comprada_em);
CREATE INDEX ix_avaliacao_pendentes ON avaliacao (avaliada_em) WHERE status_analise = 'PENDENTE';

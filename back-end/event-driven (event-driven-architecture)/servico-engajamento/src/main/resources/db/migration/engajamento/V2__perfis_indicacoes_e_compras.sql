CREATE TABLE perfil (
    usuario_id       UUID PRIMARY KEY,
    nivel            VARCHAR(10)    NOT NULL,
    total_doze_meses NUMERIC(14, 2) NOT NULL,
    atualizado_em    TIMESTAMPTZ    NOT NULL
);

-- RN14: one referrer per referred user. primeira_compra_id says the decision was taken, with or without a bonus.
CREATE TABLE indicacao (
    indicado_id        UUID PRIMARY KEY,
    indicador_id       UUID        NOT NULL,
    bonus_pago         BOOLEAN     NOT NULL DEFAULT FALSE,
    primeira_compra_id UUID,
    decidida_em        TIMESTAMPTZ
);

-- A local copy of the confirmed purchases: the 12-month total, the first purchase and the ranking come from it.
CREATE TABLE compra_confirmada_local (
    compra_id     UUID PRIMARY KEY,
    usuario_id    UUID           NOT NULL,
    valor         NUMERIC(12, 2) NOT NULL,
    confirmada_em TIMESTAMPTZ    NOT NULL
);

CREATE INDEX ix_compra_local_usuario ON compra_confirmada_local (usuario_id, confirmada_em);
CREATE INDEX ix_compra_local_mes ON compra_confirmada_local (confirmada_em);

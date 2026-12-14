CREATE TABLE vistoria
(
    id            UUID PRIMARY KEY,
    contrato_id   UUID        NOT NULL,
    tipo          VARCHAR(10) NOT NULL CHECK (tipo IN ('ENTRADA', 'SAIDA')),
    inquilino_id  UUID        NOT NULL,
    agendada_para DATE        NOT NULL,
    status        VARCHAR(20) NOT NULL CHECK (status IN ('AGENDADA', 'CONCLUIDA')),
    vistoriador   VARCHAR(60),
    concluida_em  TIMESTAMPTZ,
    versao        BIGINT      NOT NULL,
    -- One entry and one exit inspection per lease, even if the scheduling event is delivered twice.
    UNIQUE (contrato_id, tipo)
);

CREATE TABLE ambiente
(
    id          UUID PRIMARY KEY,
    vistoria_id UUID        NOT NULL REFERENCES vistoria (id),
    nome        VARCHAR(80) NOT NULL,
    itens       JSONB       NOT NULL,
    UNIQUE (vistoria_id, nome)
);

CREATE TABLE reparo
(
    id          UUID PRIMARY KEY,
    vistoria_id UUID           NOT NULL REFERENCES vistoria (id),
    ambiente    VARCHAR(80)    NOT NULL,
    item        VARCHAR(80)    NOT NULL,
    descricao   VARCHAR(200)   NOT NULL,
    orcamento   NUMERIC(12, 2) NOT NULL CHECK (orcamento > 0),
    apontado_em TIMESTAMPTZ    NOT NULL,
    status      VARCHAR(20)    NOT NULL CHECK (status IN ('APONTADO', 'CONTESTADO', 'MANTIDO', 'CANCELADO'))
);

GRANT USAGE ON SCHEMA vistorias TO ${usuarioAplicacao};
GRANT SELECT, INSERT, UPDATE ON vistoria, reparo TO ${usuarioAplicacao};
GRANT SELECT, INSERT ON ambiente TO ${usuarioAplicacao};

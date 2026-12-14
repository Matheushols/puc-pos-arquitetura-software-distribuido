-- Local projection of the lease (section 11.4): only what billing needs, no foreign key to locacao.
CREATE TABLE contrato_financeiro
(
    contrato_id      UUID PRIMARY KEY,
    proprietario_id  UUID          NOT NULL,
    inquilino_id     UUID          NOT NULL,
    inicio           DATE          NOT NULL,
    fim              DATE          NOT NULL,
    dia_vencimento   SMALLINT      NOT NULL,
    multa_pct        NUMERIC(5, 2) NOT NULL,
    juros_mes_pct    NUMERIC(5, 2) NOT NULL,
    taxa_adm_pct     NUMERIC(5, 2) NOT NULL,
    devolucao        DATE,
    multa_rescisoria NUMERIC(12, 2),
    status           VARCHAR(20)   NOT NULL CHECK (status IN ('ATIVO', 'EM_SAIDA', 'ACERTADO')),
    versao           BIGINT        NOT NULL
);

-- The initial rent and each review, from the day it applies.
CREATE TABLE aluguel_vigente
(
    contrato_id UUID           NOT NULL REFERENCES contrato_financeiro (contrato_id),
    desde       DATE           NOT NULL,
    valor       NUMERIC(12, 2) NOT NULL,
    PRIMARY KEY (contrato_id, desde)
);

CREATE TABLE cobranca
(
    id            UUID PRIMARY KEY,
    contrato_id   UUID           NOT NULL,
    competencia   CHAR(7)        NOT NULL,
    tipo          VARCHAR(20)    NOT NULL CHECK (tipo IN ('ALUGUEL', 'DIFERENCA_ACERTO', 'REPARO')),
    descricao     VARCHAR(200)   NOT NULL,
    valor         NUMERIC(12, 2) NOT NULL CHECK (valor > 0),
    vencimento    DATE           NOT NULL,
    multa_pct     NUMERIC(5, 2)  NOT NULL,
    juros_mes_pct NUMERIC(5, 2)  NOT NULL,
    status        VARCHAR(20)    NOT NULL
        CHECK (status IN ('ABERTA', 'VENCIDA', 'PAGA', 'PAGA_COM_ENCARGOS', 'COMPENSADA')),
    quitada_em    DATE,
    valor_pago    NUMERIC(12, 2),
    multa         NUMERIC(12, 2),
    juros         NUMERIC(12, 2),
    versao        BIGINT         NOT NULL
);
-- One rent charge per month, even if two jobs run at the same time.
CREATE UNIQUE INDEX cobranca_aluguel_por_competencia ON cobranca (contrato_id, competencia) WHERE tipo = 'ALUGUEL';
CREATE INDEX cobranca_em_aberto ON cobranca (vencimento) WHERE status IN ('ABERTA', 'VENCIDA');

CREATE TABLE repasse
(
    id              UUID PRIMARY KEY,
    -- One transfer per payment, even if PagamentoRegistrado is delivered twice.
    cobranca_id     UUID           NOT NULL UNIQUE REFERENCES cobranca (id),
    contrato_id     UUID           NOT NULL,
    proprietario_id UUID           NOT NULL,
    bruto           NUMERIC(12, 2) NOT NULL,
    taxa            NUMERIC(12, 2) NOT NULL,
    liquido         NUMERIC(12, 2) NOT NULL,
    previsto        DATE           NOT NULL,
    status          VARCHAR(20)    NOT NULL CHECK (status IN ('PREVISTO', 'REALIZADO')),
    versao          BIGINT         NOT NULL
);
CREATE INDEX repasse_por_proprietario ON repasse (proprietario_id, previsto);

CREATE TABLE conta_caucao
(
    contrato_id   UUID PRIMARY KEY,
    depositado    NUMERIC(12, 2) NOT NULL,
    rendimentos   NUMERIC(12, 2) NOT NULL,
    acertada_em   DATE,
    debitos       TEXT,
    total_debitos NUMERIC(12, 2),
    devolvido     NUMERIC(12, 2),
    cobrado       NUMERIC(12, 2),
    versao        BIGINT         NOT NULL
);

GRANT USAGE ON SCHEMA financeiro TO ${usuarioAplicacao};
GRANT SELECT, INSERT, UPDATE ON contrato_financeiro, cobranca, repasse, conta_caucao TO ${usuarioAplicacao};
GRANT SELECT, INSERT ON aluguel_vigente TO ${usuarioAplicacao};

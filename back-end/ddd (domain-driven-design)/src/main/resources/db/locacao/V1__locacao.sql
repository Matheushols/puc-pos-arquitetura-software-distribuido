-- Local copy of the ads of the Anúncios context (customer/supplier): only what a proposal needs.
CREATE TABLE anuncio_ofertado
(
    anuncio_id      UUID PRIMARY KEY,
    proprietario_id UUID           NOT NULL,
    valor_pedido    NUMERIC(12, 2) NOT NULL,
    disponivel      BOOLEAN        NOT NULL
);

CREATE TABLE proposta
(
    id               UUID PRIMARY KEY,
    anuncio_id       UUID        NOT NULL,
    interessado_id   UUID        NOT NULL,
    proprietario_id  UUID        NOT NULL,
    entrada_desejada DATE        NOT NULL,
    status           VARCHAR(20) NOT NULL
        CHECK (status IN ('EM_NEGOCIACAO', 'ACEITA', 'RECUSADA', 'EXPIRADA', 'ENCERRADA')),
    versao           BIGINT      NOT NULL
);
CREATE INDEX proposta_em_negociacao_por_anuncio ON proposta (anuncio_id) WHERE status = 'EM_NEGOCIACAO';

-- Rounds never change once made: the application may only insert them.
CREATE TABLE rodada_negociacao
(
    proposta_id UUID           NOT NULL REFERENCES proposta (id),
    numero      SMALLINT       NOT NULL CHECK (numero BETWEEN 1 AND 5),
    autor       VARCHAR(20)    NOT NULL CHECK (autor IN ('INTERESSADO', 'PROPRIETARIO')),
    valor       NUMERIC(12, 2) NOT NULL CHECK (valor > 0),
    em          TIMESTAMPTZ    NOT NULL,
    valida_ate  TIMESTAMPTZ    NOT NULL,
    PRIMARY KEY (proposta_id, numero)
);

-- Section 20: income and CPF only here, encrypted; the details are erased 90 days after the decision.
CREATE TABLE analise_inquilino
(
    proposta_id         UUID PRIMARY KEY REFERENCES proposta (id),
    analista_id         UUID           NOT NULL,
    aluguel             NUMERIC(12, 2) NOT NULL,
    renda_total_cifrada TEXT           NOT NULL,
    rendas_cifradas     TEXT,
    decidida_em         TIMESTAMPTZ    NOT NULL,
    versao              BIGINT         NOT NULL
);

CREATE TABLE contrato
(
    id                     UUID PRIMARY KEY,
    -- A proposal gives rise to at most one lease.
    proposta_id            UUID           NOT NULL UNIQUE REFERENCES proposta (id),
    anuncio_id             UUID           NOT NULL,
    proprietario_id        UUID           NOT NULL,
    inquilino_id           UUID           NOT NULL,
    inicio                 DATE           NOT NULL,
    fim                    DATE           NOT NULL CHECK (fim > inicio),
    aluguel_inicial        NUMERIC(12, 2) NOT NULL CHECK (aluguel_inicial > 0),
    dia_vencimento         SMALLINT       NOT NULL CHECK (dia_vencimento BETWEEN 1 AND 28),
    indice                 VARCHAR(10)    NOT NULL CHECK (indice IN ('IPCA', 'IGPM')),
    -- "Only one guarantee" reaching the database: one column, never null, one of the three kinds.
    garantia_modalidade    VARCHAR(20)    NOT NULL CHECK (garantia_modalidade IN ('CAUCAO', 'FIANCA', 'SEGURO_FIANCA')),
    garantia_dados         TEXT           NOT NULL,
    multa_alugueis         SMALLINT       NOT NULL CHECK (multa_alugueis >= 0),
    encargo_multa_pct      NUMERIC(5, 2)  NOT NULL,
    encargo_juros_mes_pct  NUMERIC(5, 2)  NOT NULL,
    assinaturas_pendentes  VARCHAR(60)    NOT NULL,
    criado_em              TIMESTAMPTZ    NOT NULL,
    assinado_em            TIMESTAMPTZ,
    rescisao_devolucao     DATE,
    rescisao_motivo        VARCHAR(40),
    rescisao_multa         NUMERIC(12, 2),
    rescisao_solicitada_em TIMESTAMPTZ,
    encerrado_em           DATE,
    status                 VARCHAR(30)    NOT NULL CHECK (status IN ('AGUARDANDO_ASSINATURA', 'VIGENTE', 'EM_RESCISAO',
                                                                     'EM_ENCERRAMENTO', 'ENCERRADO', 'CANCELADO')),
    versao                 BIGINT         NOT NULL
);
CREATE INDEX contrato_vigente ON contrato (status) WHERE status = 'VIGENTE';

-- Section 20: the application user can insert a review but never change or delete one.
CREATE TABLE reajuste
(
    contrato_id    UUID           NOT NULL REFERENCES contrato (id),
    data           DATE           NOT NULL,
    valor_anterior NUMERIC(12, 2) NOT NULL,
    novo_valor     NUMERIC(12, 2) NOT NULL,
    indice         VARCHAR(10)    NOT NULL,
    percentual     NUMERIC(7, 2)  NOT NULL,
    PRIMARY KEY (contrato_id, data)
);

GRANT USAGE ON SCHEMA locacao TO ${usuarioAplicacao};
GRANT SELECT, INSERT, UPDATE ON anuncio_ofertado, proposta, analise_inquilino, contrato TO ${usuarioAplicacao};
GRANT SELECT, INSERT ON rodada_negociacao, reajuste TO ${usuarioAplicacao};

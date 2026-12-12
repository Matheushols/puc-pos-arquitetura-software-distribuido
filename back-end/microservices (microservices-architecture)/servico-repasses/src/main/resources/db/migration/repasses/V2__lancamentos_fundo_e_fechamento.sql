-- Section 8.4, trilha_repasses. Money in NUMERIC, minutes in seconds (the unit of RN09 events).

-- Copy of the Catalogo kept by events: who is the instructor of each course.
CREATE TABLE curso (
    curso_id     VARCHAR(80) PRIMARY KEY,
    instrutor_id VARCHAR(64)  NOT NULL,
    titulo       VARCHAR(200) NOT NULL
);

-- RN16: gross subscription revenue of the month, one line per approved charge.
CREATE TABLE receita_assinatura (
    cobranca_id   UUID PRIMARY KEY,
    assinatura_id UUID          NOT NULL,
    competencia   CHAR(7)       NOT NULL,
    valor         NUMERIC(10,2) NOT NULL,
    estornada     BOOLEAN       NOT NULL DEFAULT false
);

CREATE INDEX ix_receita_competencia ON receita_assinatura (competencia);

CREATE TABLE minutos_mes (
    instrutor_id VARCHAR(64) NOT NULL,
    curso_id     VARCHAR(80) NOT NULL,
    competencia  CHAR(7)     NOT NULL,
    segundos     BIGINT      NOT NULL,
    PRIMARY KEY (instrutor_id, curso_id, competencia)
);

CREATE TABLE fechamento_mes (
    competencia                 CHAR(7) PRIMARY KEY,
    receita_liquida_assinaturas NUMERIC(12,2) NOT NULL,
    fundo                       NUMERIC(12,2) NOT NULL,
    minutos_totais              BIGINT        NOT NULL,
    status                      VARCHAR(20)   NOT NULL,
    fechado_em                  TIMESTAMPTZ   NOT NULL
);

CREATE TABLE lancamento_repasse (
    id           UUID PRIMARY KEY,
    instrutor_id VARCHAR(64)   NOT NULL,
    competencia  CHAR(7)       NOT NULL,
    origem       VARCHAR(20)   NOT NULL,
    origem_id    VARCHAR(80)   NOT NULL,
    curso_id     VARCHAR(80),
    valor        NUMERIC(12,2) NOT NULL,
    status       VARCHAR(20)   NOT NULL,
    criado_em    TIMESTAMPTZ   NOT NULL,
    confirmar_em TIMESTAMPTZ,
    -- The same sale never makes two entries.
    CONSTRAINT ux_lancamento_origem UNIQUE (origem, origem_id)
);

CREATE INDEX ix_lancamento_instrutor ON lancamento_repasse (instrutor_id, competencia);
CREATE INDEX ix_lancamento_provisorio ON lancamento_repasse (status, confirmar_em);

-- Section 8.4, trilha_assinaturas. Money is NUMERIC(10,2), never floating point.
CREATE TABLE assinatura (
    id                UUID PRIMARY KEY,
    aluno_id          VARCHAR(64)   NOT NULL,
    valor             NUMERIC(10,2) NOT NULL,
    inicio            DATE,
    proxima_cobranca  DATE,
    proxima_tentativa DATE,
    tentativas        INT           NOT NULL DEFAULT 0,
    status            VARCHAR(20)   NOT NULL,
    criada_em         TIMESTAMPTZ   NOT NULL
);

-- One subscription per student, among the ones that are not over.
CREATE UNIQUE INDEX ux_assinatura_vigente ON assinatura (aluno_id)
    WHERE status IN ('PENDENTE', 'ATIVA', 'EM_ATRASO', 'SUSPENSA', 'CANCELADA');
CREATE INDEX ix_assinatura_renovacao ON assinatura (status, proxima_cobranca, proxima_tentativa);

CREATE TABLE compra_avulsa (
    id        UUID PRIMARY KEY,
    aluno_id  VARCHAR(64)   NOT NULL,
    curso_id  VARCHAR(80)   NOT NULL,
    valor     NUMERIC(10,2) NOT NULL,
    criada_em TIMESTAMPTZ   NOT NULL,
    paga_em   TIMESTAMPTZ,
    status    VARCHAR(20)   NOT NULL
);

-- A course is bought once (RN04): only one purchase waiting or paid per student and course.
CREATE UNIQUE INDEX ux_compra_vigente ON compra_avulsa (aluno_id, curso_id) WHERE status IN ('PENDENTE', 'PAGA');

CREATE TABLE cobranca (
    id            UUID PRIMARY KEY,
    assinatura_id UUID REFERENCES assinatura (id),
    compra_id     UUID REFERENCES compra_avulsa (id),
    tipo          VARCHAR(20)   NOT NULL,
    valor         NUMERIC(10,2) NOT NULL,
    taxa          NUMERIC(10,2) NOT NULL,
    id_gateway    VARCHAR(80)   NOT NULL UNIQUE,
    status        VARCHAR(20)   NOT NULL,
    criada_em     TIMESTAMPTZ   NOT NULL,
    decidida_em   TIMESTAMPTZ,
    CONSTRAINT ck_cobranca_de_uma_coisa CHECK ((assinatura_id IS NULL) <> (compra_id IS NULL))
);

CREATE INDEX ix_cobranca_assinatura ON cobranca (assinatura_id);
CREATE INDEX ix_cobranca_compra ON cobranca (compra_id);

-- Copy of the Catalogo kept by events: price and whether the course is on sale (section 10.3).
CREATE TABLE curso_a_venda (
    curso_id  VARCHAR(80) PRIMARY KEY,
    titulo    VARCHAR(200)  NOT NULL,
    preco     NUMERIC(10,2) NOT NULL,
    versao    INT           NOT NULL,
    publicado BOOLEAN       NOT NULL
);

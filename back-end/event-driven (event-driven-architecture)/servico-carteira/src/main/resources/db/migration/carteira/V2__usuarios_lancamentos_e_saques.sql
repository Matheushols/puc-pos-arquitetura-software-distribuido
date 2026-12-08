-- Personal data lives only here, encrypted (section 18). email_hash keeps e-mails unique without storing them in clear.
CREATE TABLE usuario (
    id                UUID PRIMARY KEY,
    nome              VARCHAR(120) NOT NULL,
    email_cifrado     VARCHAR(400) NOT NULL,
    email_hash        VARCHAR(64)  NOT NULL UNIQUE,
    chave_pix_cifrada VARCHAR(400) NOT NULL,
    codigo_indicacao  VARCHAR(20)  NOT NULL UNIQUE,
    indicado_por      UUID REFERENCES usuario (id),
    criado_em         TIMESTAMPTZ  NOT NULL
);

-- RN12: the statement is append-only. The balance is always computed from it.
CREATE TABLE lancamento (
    id            UUID PRIMARY KEY,
    usuario_id    UUID           NOT NULL REFERENCES usuario (id),
    tipo          VARCHAR(30)    NOT NULL,
    valor         NUMERIC(12, 2) NOT NULL CHECK (valor > 0),
    origem        VARCHAR(40)    NOT NULL,
    referencia_id UUID           NOT NULL,
    evento_origem UUID,
    criado_em     TIMESTAMPTZ    NOT NULL,
    -- One entry per source event and user: the same CashbackLiberado never credits twice (section 8.5).
    CONSTRAINT uq_lancamento_evento UNIQUE (evento_origem, usuario_id)
);

CREATE INDEX ix_lancamento_usuario ON lancamento (usuario_id, criado_em);
-- A withdrawal is debited once and reversed at most once.
CREATE UNIQUE INDEX uq_lancamento_saque ON lancamento (referencia_id, tipo) WHERE tipo IN ('SAQUE', 'SAQUE_ESTORNO');

CREATE TABLE saque (
    id            UUID PRIMARY KEY,
    usuario_id    UUID           NOT NULL REFERENCES usuario (id),
    valor         NUMERIC(12, 2) NOT NULL,
    status        VARCHAR(20)    NOT NULL,
    id_pix        VARCHAR(60) UNIQUE,
    motivo_falha  VARCHAR(255),
    solicitado_em TIMESTAMPTZ    NOT NULL,
    concluido_em  TIMESTAMPTZ,
    correlacao_id UUID           NOT NULL,
    versao        BIGINT         NOT NULL DEFAULT 0
);

-- RN11: one withdrawal in progress per user, guaranteed by the database.
CREATE UNIQUE INDEX uq_saque_em_andamento ON saque (usuario_id) WHERE status IN ('SOLICITADO', 'EM_PROCESSAMENTO');
CREATE INDEX ix_saque_solicitados ON saque (solicitado_em) WHERE status = 'SOLICITADO';

-- Section 8.4, trilha_aprendizado. PostgreSQL is the source of truth; Redis only absorbs the writes of the player.

-- Copy of the Catalogo kept by events (section 10.3): only what judging the progress needs.
CREATE TABLE curso (
    curso_id       VARCHAR(80) PRIMARY KEY,
    versao         INT          NOT NULL,
    titulo         VARCHAR(200) NOT NULL,
    instrutor_nome VARCHAR(200) NOT NULL,
    publicado      BOOLEAN      NOT NULL
);

CREATE TABLE aula (
    curso_id         VARCHAR(80) NOT NULL REFERENCES curso (curso_id) ON DELETE CASCADE,
    aula_id          VARCHAR(80) NOT NULL,
    ordem            INT         NOT NULL,
    duracao_segundos INT         NOT NULL CHECK (duracao_segundos > 0),
    PRIMARY KEY (curso_id, aula_id)
);

-- Copy of the accesses kept by AcessoConcedido; curso_id is null for the subscription.
CREATE TABLE acesso (
    referencia_id UUID PRIMARY KEY,
    aluno_id      VARCHAR(64) NOT NULL,
    origem        VARCHAR(20) NOT NULL,
    curso_id      VARCHAR(80),
    ativo         BOOLEAN     NOT NULL
);

CREATE INDEX ix_acesso_aluno ON acesso (aluno_id) WHERE ativo;

CREATE TABLE matricula (
    id                UUID PRIMARY KEY,
    aluno_id          VARCHAR(64)  NOT NULL,
    curso_id          VARCHAR(80)  NOT NULL,
    origem            VARCHAR(20)  NOT NULL,
    status            VARCHAR(20)  NOT NULL,
    percentual        NUMERIC(4,1) NOT NULL DEFAULT 0,
    liberou_avaliacao BOOLEAN      NOT NULL DEFAULT false,
    criada_em         TIMESTAMPTZ  NOT NULL,
    concluida_em      TIMESTAMPTZ
);

CREATE UNIQUE INDEX ux_matricula_vigente ON matricula (aluno_id, curso_id) WHERE status <> 'REVOGADA';

CREATE TABLE progresso_aula (
    matricula_id        UUID        NOT NULL REFERENCES matricula (id),
    aula_id             VARCHAR(80) NOT NULL,
    ultima_posicao      INT         NOT NULL,
    segundos_assistidos INT         NOT NULL,
    concluida           BOOLEAN     NOT NULL,
    atualizado_em       TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (matricula_id, aula_id)
);

-- RN09: seconds that count for the payout, already limited to the lesson duration in the month.
CREATE TABLE minutos_dia (
    aluno_id VARCHAR(64) NOT NULL,
    aula_id  VARCHAR(80) NOT NULL,
    dia      DATE        NOT NULL,
    curso_id VARCHAR(80) NOT NULL,
    segundos INT         NOT NULL,
    PRIMARY KEY (aluno_id, aula_id, dia)
);

CREATE INDEX ix_minutos_dia ON minutos_dia (dia);

-- Days already sent as MinutosAssistidosDoDia: the midnight job runs on every instance, publishes once.
CREATE TABLE dia_consolidado (
    dia           DATE PRIMARY KEY,
    consolidado_em TIMESTAMPTZ NOT NULL
);

-- Section 8.4, trilha_avaliacoes.
CREATE TABLE avaliacao (
    id            UUID PRIMARY KEY,
    aluno_id      VARCHAR(64)   NOT NULL,
    curso_id      VARCHAR(80)   NOT NULL,
    nota          SMALLINT      NOT NULL CHECK (nota BETWEEN 1 AND 5),
    comentario    VARCHAR(2000),
    moderacao     VARCHAR(20)   NOT NULL,
    criada_em     TIMESTAMPTZ   NOT NULL,
    atualizada_em TIMESTAMPTZ   NOT NULL,
    -- RN13: one review per student and course; a second one updates the first.
    CONSTRAINT ux_avaliacao_aluno_curso UNIQUE (aluno_id, curso_id)
);

CREATE INDEX ix_avaliacao_curso ON avaliacao (curso_id);

-- RN13: students who passed 30% of a course, kept by the ProgressoMarcado event.
CREATE TABLE elegivel (
    aluno_id   VARCHAR(64)  NOT NULL,
    curso_id   VARCHAR(80)  NOT NULL,
    percentual NUMERIC(4,1) NOT NULL,
    ativo      BOOLEAN      NOT NULL,
    PRIMARY KEY (aluno_id, curso_id)
);

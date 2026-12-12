-- Section 8.4, trilha_certificados.
CREATE TABLE certificado (
    id             UUID PRIMARY KEY,
    codigo_publico CHAR(13)     NOT NULL UNIQUE,
    matricula_id   UUID         NOT NULL,
    aluno_id       VARCHAR(64)  NOT NULL,
    curso_id       VARCHAR(80)  NOT NULL,
    nome_aluno     VARCHAR(200) NOT NULL,
    titulo_curso   VARCHAR(200) NOT NULL,
    instrutor_nome VARCHAR(200) NOT NULL,
    carga_horas    INT          NOT NULL CHECK (carga_horas > 0),
    concluido_em   DATE         NOT NULL,
    status         VARCHAR(20)  NOT NULL,
    emitido_em     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    revogado_em    TIMESTAMPTZ
);

-- One valid certificate per student and course (T15: CursoConcluido delivered twice).
CREATE UNIQUE INDEX ux_certificado_valido ON certificado (aluno_id, curso_id) WHERE status = 'VALIDO';

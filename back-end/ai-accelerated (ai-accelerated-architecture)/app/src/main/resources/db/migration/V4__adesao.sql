CREATE TABLE adesao.assinante
(
    id            UUID PRIMARY KEY,
    -- Section 20: the name encrypted (AES-256-GCM) and the CPF only as a keyed hash.
    nome_cifrado  TEXT        NOT NULL,
    cpf_hash      CHAR(64)    NOT NULL UNIQUE,
    -- BCrypt of the password returned once, when the person joins.
    senha_hash    VARCHAR(80),
    status        VARCHAR(12) NOT NULL
        CHECK (status IN ('SOLICITADO', 'EM_ESPERA', 'APROVADO', 'ATIVO', 'SAINDO', 'ENCERRADO')),
    usina_id      UUID,
    solicitado_em TIMESTAMPTZ NOT NULL,
    -- Order of the waiting list of the plant (RF09).
    espera_desde  TIMESTAMPTZ,
    -- First cycle of the quota (RN04) and first cycle without it (RN09).
    ativo_desde   DATE,
    -- The list with this subscriber reached the distributor.
    na_lista      BOOLEAN     NOT NULL DEFAULT FALSE,
    sai_em        DATE
);
CREATE INDEX assinante_na_espera ON adesao.assinante (usina_id, espera_desde) WHERE status = 'EM_ESPERA';
CREATE INDEX assinante_em_transicao ON adesao.assinante (status) WHERE status IN ('APROVADO', 'SAINDO');

CREATE TABLE adesao.unidade_consumidora
(
    numero_uc             VARCHAR(30) PRIMARY KEY,
    assinante_id          UUID        NOT NULL REFERENCES adesao.assinante,
    distribuidora         VARCHAR(60) NOT NULL,
    -- The consumption of a home reveals its habits (section 15.3), so it is encrypted too.
    consumo_medio_cifrado TEXT        NOT NULL
);
CREATE INDEX unidade_por_assinante ON adesao.unidade_consumidora (assinante_id);

CREATE TABLE foto (
    id            uuid PRIMARY KEY,
    prova_id      uuid         NOT NULL,
    chave_s3      varchar(200) NOT NULL UNIQUE,
    status        varchar(20)  NOT NULL,
    recebida_em   timestamptz,
    evento_em     timestamptz,
    processada_em timestamptz,
    criada_em     timestamptz  NOT NULL DEFAULT now()
);

-- Outbox: received photos whose event did not reach the broker yet.
CREATE INDEX foto_evento_pendente ON foto (recebida_em) WHERE status = 'RECEBIDA' AND evento_em IS NULL;

-- RN10: several numbers per photo, and the search goes by number.
CREATE TABLE foto_numero (
    foto_id      uuid NOT NULL REFERENCES foto (id) ON DELETE CASCADE,
    numero_peito int  NOT NULL,
    confianca    real NOT NULL,
    PRIMARY KEY (foto_id, numero_peito)
);

CREATE INDEX foto_por_numero ON foto_numero (numero_peito);

-- The function Número na foto writes here with its own user, and only here.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'funcao_fotos') THEN
        GRANT SELECT (id, status), UPDATE (status, processada_em) ON foto TO funcao_fotos;
        GRANT SELECT, INSERT ON foto_numero TO funcao_fotos;
    END IF;
END
$$;

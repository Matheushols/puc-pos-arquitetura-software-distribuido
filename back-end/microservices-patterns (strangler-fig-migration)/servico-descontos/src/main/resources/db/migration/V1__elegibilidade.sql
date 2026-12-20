-- Section 20: only the keyed hash of the CPF is stored, never the CPF.
CREATE TABLE elegibilidade (
    cpf_hash      char(64)      NOT NULL,
    sku           varchar(14)   NOT NULL,
    percentual    numeric(5, 2) NOT NULL CHECK (percentual BETWEEN 0 AND 90),
    consultada_em timestamptz   NOT NULL,
    PRIMARY KEY (cpf_hash, sku)
);
CREATE INDEX elegibilidade_consultada_em ON elegibilidade (consultada_em);

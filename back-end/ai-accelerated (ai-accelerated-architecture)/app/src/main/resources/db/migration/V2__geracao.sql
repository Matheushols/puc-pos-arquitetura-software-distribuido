CREATE TABLE geracao.usina
(
    id               UUID PRIMARY KEY,
    nome             VARCHAR(100)  NOT NULL UNIQUE,
    potencia_kwp     NUMERIC(10, 2) NOT NULL CHECK (potencia_kwp > 0),
    distribuidora    VARCHAR(60)   NOT NULL,
    conexao          DATE          NOT NULL,
    -- Share of the nominal power that becomes energy over a month: the expected generation sizes the quotas (RN03).
    fator_capacidade NUMERIC(4, 3) NOT NULL CHECK (fator_capacidade > 0 AND fator_capacidade < 1)
);

CREATE TABLE geracao.geracao_diaria
(
    usina_id     UUID           NOT NULL REFERENCES geracao.usina,
    dia          DATE           NOT NULL,
    injetada_kwh NUMERIC(12, 2) NOT NULL CHECK (injetada_kwh >= 0),
    PRIMARY KEY (usina_id, dia)
);

CREATE TABLE geracao.geracao_mensal
(
    usina_id     UUID           NOT NULL REFERENCES geracao.usina,
    mes          CHAR(7)        NOT NULL,
    injetada_kwh NUMERIC(14, 2) NOT NULL CHECK (injetada_kwh >= 0),
    PRIMARY KEY (usina_id, mes)
);

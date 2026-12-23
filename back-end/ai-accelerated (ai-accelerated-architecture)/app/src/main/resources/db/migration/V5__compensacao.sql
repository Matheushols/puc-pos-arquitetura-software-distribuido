-- What this module needs to know about the others, copied from their events.
CREATE TABLE compensacao.usina
(
    id            UUID PRIMARY KEY,
    distribuidora VARCHAR(60) NOT NULL,
    conexao       DATE        NOT NULL
);

CREATE TABLE compensacao.participante
(
    usina_id   UUID          NOT NULL REFERENCES compensacao.usina,
    ciclo      CHAR(7)       NOT NULL,
    numero_uc  VARCHAR(30)   NOT NULL,
    percentual NUMERIC(5, 2) NOT NULL,
    PRIMARY KEY (usina_id, ciclo, numero_uc)
);

CREATE TABLE compensacao.geracao_da_usina
(
    usina_id     UUID           NOT NULL,
    mes          CHAR(7)        NOT NULL,
    injetada_kwh NUMERIC(14, 2) NOT NULL,
    PRIMARY KEY (usina_id, mes)
);

-- ADR-SOL-05: tariffs, percentages and dates of the law are data with a start date. They change by a reviewed
-- data migration, never in the code.
CREATE TABLE compensacao.tarifa_vigencia
(
    distribuidora VARCHAR(60)   NOT NULL,
    vigente_desde DATE          NOT NULL,
    total_por_kwh NUMERIC(8, 5) NOT NULL CHECK (total_por_kwh > 0),
    fio_b_por_kwh NUMERIC(8, 5) NOT NULL CHECK (fio_b_por_kwh >= 0 AND fio_b_por_kwh <= total_por_kwh),
    PRIMARY KEY (distribuidora, vigente_desde)
);

-- How each distributor applies a tariff that changes in the middle of the month (T08).
CREATE TABLE compensacao.regra_de_vigencia
(
    distribuidora VARCHAR(60) PRIMARY KEY,
    regra         VARCHAR(24) NOT NULL CHECK (regra IN ('PROPORCIONAL_AOS_DIAS', 'INICIO_DO_MES'))
);

CREATE TABLE compensacao.transicao_fio_b
(
    ano                       INTEGER PRIMARY KEY,
    percentual_nao_compensado NUMERIC(5, 2) NOT NULL CHECK (percentual_nao_compensado BETWEEN 0 AND 100)
);

-- RN06: only plants connected after this date are in the transition. A single row.
CREATE TABLE compensacao.marco_da_transicao
(
    unico          BOOLEAN PRIMARY KEY DEFAULT TRUE CHECK (unico),
    conectada_apos DATE NOT NULL
);

CREATE TABLE compensacao.desconto_da_assinatura
(
    vigente_desde DATE PRIMARY KEY,
    percentual    NUMERIC(5, 2) NOT NULL CHECK (percentual BETWEEN 0 AND 100)
);

-- One report per distributor and month. The row is also the lock of the monthly closing.
CREATE TABLE compensacao.relatorio
(
    distribuidora VARCHAR(60) NOT NULL,
    mes           CHAR(7)     NOT NULL,
    arquivo_hash  CHAR(64)    NOT NULL,
    status        VARCHAR(10) NOT NULL CHECK (status IN ('IMPORTADO', 'APROVADO')),
    importado_em  TIMESTAMPTZ NOT NULL,
    aprovado_em   TIMESTAMPTZ,
    PRIMARY KEY (distribuidora, mes)
);

CREATE TABLE compensacao.compensacao
(
    numero_uc      VARCHAR(30)    NOT NULL,
    mes            CHAR(7)        NOT NULL,
    compensado_kwh NUMERIC(12, 2) NOT NULL CHECK (compensado_kwh >= 0),
    saldo_kwh      NUMERIC(12, 2) NOT NULL CHECK (saldo_kwh >= 0),
    PRIMARY KEY (numero_uc, mes)
);

CREATE TABLE compensacao.demonstrativo
(
    numero_uc      VARCHAR(30)    NOT NULL,
    mes            CHAR(7)        NOT NULL,
    usina_id       UUID           NOT NULL,
    status         VARCHAR(10)    NOT NULL CHECK (status IN ('CALCULADO', 'PENDENTE')),
    compensado_kwh NUMERIC(12, 2),
    valor_por_kwh  NUMERIC(10, 6),
    economia       NUMERIC(12, 2),
    assinatura     NUMERIC(12, 2),
    PRIMARY KEY (numero_uc, mes),
    -- Section 20: nobody is ever charged more than they saved.
    CONSTRAINT assinatura_ate_a_economia CHECK (assinatura <= economia),
    CONSTRAINT pendente_sem_valores CHECK (
        (status = 'PENDENTE' AND num_nonnulls(compensado_kwh, valor_por_kwh, economia, assinatura) = 0) OR
        (status = 'CALCULADO' AND num_nulls(compensado_kwh, valor_por_kwh, economia, assinatura) = 0))
);
CREATE INDEX demonstrativo_por_usina ON compensacao.demonstrativo (usina_id, mes);

CREATE TABLE compensacao.cobranca
(
    numero_uc  VARCHAR(30)    NOT NULL,
    mes        CHAR(7)        NOT NULL,
    valor      NUMERIC(12, 2) NOT NULL CHECK (valor > 0),
    status     VARCHAR(10)    NOT NULL CHECK (status IN ('EMITIDA', 'PAGA')),
    id_externo VARCHAR(60)    NOT NULL UNIQUE,
    pix        VARCHAR(200)   NOT NULL,
    paga_em    TIMESTAMPTZ,
    PRIMARY KEY (numero_uc, mes),
    FOREIGN KEY (numero_uc, mes) REFERENCES compensacao.demonstrativo
);

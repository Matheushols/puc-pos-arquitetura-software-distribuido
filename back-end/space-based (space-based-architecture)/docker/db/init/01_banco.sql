-- Written only by the data writer (plateia-gravador), read by the data reader and the reports (section 8.5).
-- Entities arrive through different Kafka keys, so there is no order between them and no foreign key across them.

CREATE TABLE show (
    id                VARCHAR(60)  PRIMARY KEY,
    nome              VARCHAR(200) NOT NULL,
    local             VARCHAR(200) NOT NULL,
    abertura          TIMESTAMPTZ  NOT NULL,
    inicio            TIMESTAMPTZ  NOT NULL,
    lotacao           INT          NOT NULL,
    cota_meia         INT          NOT NULL,
    taxa_conveniencia NUMERIC(5,4) NOT NULL,
    versao            BIGINT       NOT NULL
);

CREATE TABLE setor (
    id            VARCHAR(10)   PRIMARY KEY,
    show_id       VARCHAR(60)   NOT NULL,
    nome          VARCHAR(100)  NOT NULL,
    tipo          VARCHAR(10)   NOT NULL,
    preco_inteira NUMERIC(10,2) NOT NULL,
    capacidade    INT           NOT NULL,
    blocos        JSONB         NOT NULL DEFAULT '[]',
    versao        BIGINT        NOT NULL
);

CREATE TABLE lugar (
    id         VARCHAR(40) PRIMARY KEY,
    setor_id   VARCHAR(10) NOT NULL,
    fila       VARCHAR(20),
    numero     INT         NOT NULL,
    estado     VARCHAR(12) NOT NULL,
    reserva_id VARCHAR(20),
    versao     BIGINT      NOT NULL
);
CREATE INDEX lugar_por_setor ON lugar (setor_id, estado);

CREATE TABLE reserva (
    id           VARCHAR(20)   PRIMARY KEY,
    show_id      VARCHAR(60)   NOT NULL,
    setor_id     VARCHAR(10)   NOT NULL,
    estado       VARCHAR(12)   NOT NULL,
    subtotal     NUMERIC(10,2) NOT NULL,
    taxa         NUMERIC(10,2) NOT NULL,
    total        NUMERIC(10,2) NOT NULL,
    criada_em    TIMESTAMPTZ   NOT NULL,
    expira_em    TIMESTAMPTZ   NOT NULL,
    id_pagamento VARCHAR(30)   UNIQUE,
    versao       BIGINT        NOT NULL
);
CREATE INDEX reserva_por_show ON reserva (show_id, estado);

CREATE TABLE item_reserva (
    id          BIGSERIAL     PRIMARY KEY,
    reserva_id  VARCHAR(20)   NOT NULL REFERENCES reserva (id) ON DELETE CASCADE,
    ordem       INT           NOT NULL,
    lugar_id    VARCHAR(40),
    hash_cpf    CHAR(64)      NOT NULL,
    -- LGPD: the CPF in clear only exists here, encrypted by the unit, for the gate to check the half price document.
    cpf_cifrado VARCHAR(100)  NOT NULL,
    tipo        VARCHAR(10)   NOT NULL,
    preco       NUMERIC(10,2) NOT NULL,
    UNIQUE (reserva_id, ordem)
);

CREATE TABLE ingresso (
    codigo       VARCHAR(20) PRIMARY KEY,
    reserva_id   VARCHAR(20) NOT NULL,
    show_id      VARCHAR(60) NOT NULL,
    setor_id     VARCHAR(10) NOT NULL,
    lugar_id     VARCHAR(40) NOT NULL,
    tipo         VARCHAR(10) NOT NULL,
    hash_cpf     CHAR(64)    NOT NULL,
    cpf_cifrado  VARCHAR(100) NOT NULL,
    qr           TEXT        NOT NULL,
    utilizado    BOOLEAN     NOT NULL DEFAULT FALSE,
    utilizado_em TIMESTAMPTZ,
    versao       BIGINT      NOT NULL
);
-- The last barrier against selling a seat twice, should anything escape the grid.
CREATE UNIQUE INDEX ingresso_lugar_unico ON ingresso (lugar_id);

-- Makes the data writer idempotent: the same change delivered twice is applied once (T18).
CREATE TABLE mudanca_aplicada (
    mudanca_id  UUID        PRIMARY KEY,
    entidade    VARCHAR(10) NOT NULL,
    entidade_id VARCHAR(60) NOT NULL,
    versao      BIGINT      NOT NULL,
    ocorrida_em TIMESTAMPTZ NOT NULL,
    aplicada_em TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX mudanca_por_ocorrencia ON mudanca_aplicada (ocorrida_em);

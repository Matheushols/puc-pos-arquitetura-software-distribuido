-- Section 8.4. The company cash, reservations and PIX transfers.
CREATE TABLE caixa (
    id               integer PRIMARY KEY CHECK (id = 1),
    saldo_disponivel numeric(14, 2) NOT NULL CHECK (saldo_disponivel >= 0)
);
INSERT INTO caixa (id, saldo_disponivel) VALUES (1, ${caixaInicial});

CREATE TABLE reserva_caixa (
    id          uuid PRIMARY KEY,
    pedido_id   uuid           NOT NULL UNIQUE,
    valor       numeric(12, 2) NOT NULL,
    status      varchar(10)    NOT NULL,
    criada_em   timestamptz    NOT NULL,
    liberada_em timestamptz
);

CREATE TABLE transferencia_pix (
    id                    uuid PRIMARY KEY,
    reserva_id            uuid           NOT NULL REFERENCES reserva_caixa (id),
    chave_destino_cifrada varchar(500)   NOT NULL,
    valor                 numeric(12, 2) NOT NULL,
    status                varchar(20)    NOT NULL,
    motivo_falha          varchar(500),
    id_fim_a_fim          varchar(40) UNIQUE,
    chave_idempotencia    varchar(100)   NOT NULL UNIQUE,
    criada_em             timestamptz    NOT NULL
);

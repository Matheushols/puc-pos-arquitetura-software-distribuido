-- Central owns the orders to drivers and the pauses they report (section 8.5).

CREATE TABLE ordem (
    id            uuid         PRIMARY KEY,
    motorista_id  bigint       NOT NULL,
    veiculo_id    integer,
    tipo          varchar(30)  NOT NULL,
    instrucao     varchar(500) NOT NULL,
    tentativas    smallint     NOT NULL DEFAULT 0,
    status        varchar(12)  NOT NULL CHECK (status IN ('PENDENTE', 'ENTREGUE', 'CONFIRMADA', 'ESCALADA')),
    criada_em     timestamptz  NOT NULL,
    criada_por    varchar(64)  NOT NULL,
    enviada_em    timestamptz,
    confirmada_em timestamptz
);
-- RN12: the driver's open orders, in the order they were created.
CREATE INDEX ordem_em_aberto ON ordem (motorista_id, criada_em) WHERE status IN ('PENDENTE', 'ENTREGUE');

-- RF10: pauses the driver reports in the app (the driving-time rule counts the stopped positions, RN10).
CREATE TABLE pausa_informada (
    motorista_id bigint      NOT NULL,
    veiculo_id   integer     NOT NULL,
    inicio       timestamptz NOT NULL,
    fim          timestamptz,
    PRIMARY KEY (motorista_id, inicio)
);

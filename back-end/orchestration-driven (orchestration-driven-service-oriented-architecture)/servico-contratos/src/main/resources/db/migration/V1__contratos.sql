-- Section 8.4. A cancellation that arrives before the contract leaves a row with only the request and the status.
CREATE TABLE contrato (
    id                    uuid PRIMARY KEY,
    pedido_id             uuid        NOT NULL UNIQUE,
    cliente_id            uuid,
    valor                 numeric(12, 2),
    taxa_mensal           numeric(6, 4),
    parcelas              integer,
    valor_parcela         numeric(12, 2),
    iof                   numeric(12, 2),
    valor_liberado        numeric(12, 2),
    cet_anual             numeric(6, 4),
    status                varchar(25) NOT NULL,
    envelope_id           varchar(100) UNIQUE,
    envelope_cancelado_em timestamptz,
    liberado_em           date,
    criado_em             timestamptz NOT NULL,
    atualizado_em         timestamptz NOT NULL
);

CREATE TABLE parcela (
    id            uuid PRIMARY KEY,
    contrato_id   uuid           NOT NULL REFERENCES contrato (id),
    numero        integer        NOT NULL,
    vencimento    date           NOT NULL,
    valor         numeric(12, 2) NOT NULL,
    juros         numeric(12, 2) NOT NULL,
    amortizacao   numeric(12, 2) NOT NULL,
    saldo_devedor numeric(12, 2) NOT NULL,
    UNIQUE (contrato_id, numero)
);

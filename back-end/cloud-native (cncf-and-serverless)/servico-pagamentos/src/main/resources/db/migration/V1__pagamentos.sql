CREATE TABLE pagamento (
    inscricao_id  uuid PRIMARY KEY,
    id_externo    varchar(80)   NOT NULL UNIQUE,
    valor         numeric(10,2) NOT NULL,
    meio          varchar(10)   NOT NULL,
    qr_code       text,
    status        varchar(20)   NOT NULL,
    criado_em     timestamptz   NOT NULL DEFAULT now(),
    atualizado_em timestamptz   NOT NULL DEFAULT now()
);

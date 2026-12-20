CREATE TABLE pagamento (
    pedido_id            uuid PRIMARY KEY,
    cartao               varchar(80)    NOT NULL,          -- token of the payment gateway, never the number
    cliente_ref          varchar(200)   NOT NULL,          -- CPF encrypted for Descontos (section 20)
    desconto_pendente    boolean        NOT NULL,
    pago_na_retirada     boolean        NOT NULL,
    id_transacao_externa varchar(80) UNIQUE,
    autorizado           numeric(12, 2) NOT NULL DEFAULT 0,
    capturado            numeric(12, 2) NOT NULL DEFAULT 0,
    status               varchar(16)    NOT NULL,
    criado_em            timestamptz    NOT NULL DEFAULT now()
);

CREATE TABLE item_pagamento (
    pedido_id      uuid           NOT NULL REFERENCES pagamento,
    sku            varchar(14)    NOT NULL,
    quantidade     integer        NOT NULL,
    preco_unitario numeric(12, 2) NOT NULL,
    desconto       numeric(12, 2) NOT NULL,                -- per unit
    removido       boolean        NOT NULL DEFAULT false,
    PRIMARY KEY (pedido_id, sku)
);

CREATE TABLE movimento_pagamento (
    id        bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pedido_id uuid           NOT NULL REFERENCES pagamento,
    tipo      varchar(20)    NOT NULL,
    valor     numeric(12, 2) NOT NULL,
    instante  timestamptz    NOT NULL DEFAULT now()
);
CREATE INDEX movimento_do_pedido ON movimento_pagamento (pedido_id, id);

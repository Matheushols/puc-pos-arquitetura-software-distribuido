-- Section 8.4. Append only.
CREATE TABLE notificacao (
    id                 uuid PRIMARY KEY,
    cliente_id         uuid,
    pedido_id          uuid          NOT NULL,
    canal              varchar(10)   NOT NULL,
    mensagem           varchar(1000) NOT NULL,
    chave_idempotencia varchar(200)  NOT NULL UNIQUE,
    enviada_em         timestamptz   NOT NULL
);
CREATE INDEX notificacao_pedido ON notificacao (pedido_id);

CREATE TABLE auditoria (
    id                 bigserial PRIMARY KEY,
    pedido_id          uuid          NOT NULL,
    passo              varchar(60)   NOT NULL,
    detalhe            varchar(2000) NOT NULL,
    ator               varchar(100)  NOT NULL,
    chave_idempotencia varchar(200)  NOT NULL UNIQUE,
    ocorrido_em        timestamptz   NOT NULL
);
CREATE INDEX auditoria_pedido ON auditoria (pedido_id);

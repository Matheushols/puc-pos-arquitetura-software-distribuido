-- The same outbox and idempotent consumer as the Java chassis (section 9.3), written for Python.
CREATE TABLE outbox (
    id          UUID PRIMARY KEY,
    topico      VARCHAR(80)  NOT NULL,
    chave       VARCHAR(80)  NOT NULL,
    tipo        VARCHAR(80)  NOT NULL,
    envelope    TEXT         NOT NULL,
    traceparent VARCHAR(80),
    criado_em   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    enviado_em  TIMESTAMPTZ
);

CREATE INDEX ix_outbox_pendente ON outbox (criado_em) WHERE enviado_em IS NULL;

CREATE TABLE evento_processado (
    consumidor    VARCHAR(80) NOT NULL,
    evento_id     UUID        NOT NULL,
    processado_em TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (consumidor, evento_id)
);

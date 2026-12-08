-- Section 10.1: the event is written here in the same transaction as the business data.
-- sequencia keeps the creation order the relay publishes in.
CREATE TABLE outbox (
    evento_id    UUID PRIMARY KEY,
    sequencia    BIGSERIAL    NOT NULL UNIQUE,
    topico       VARCHAR(40)  NOT NULL,
    chave        VARCHAR(40)  NOT NULL,
    tipo         VARCHAR(60)  NOT NULL,
    envelope     JSONB        NOT NULL,
    criado_em    TIMESTAMPTZ  NOT NULL,
    publicado_em TIMESTAMPTZ
);

CREATE INDEX ix_outbox_pendentes ON outbox (sequencia) WHERE publicado_em IS NULL;

-- Section 10.2: the events each consumer already applied. The primary key is the guarantee; Redis only saves trips.
CREATE TABLE evento_processado (
    consumidor    VARCHAR(40) NOT NULL,
    evento_id     UUID        NOT NULL,
    processado_em TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (consumidor, evento_id)
);

CREATE TABLE outbox (
    id             uuid PRIMARY KEY,
    aggregate_type varchar(40)  NOT NULL,
    aggregate_id   varchar(64)  NOT NULL,
    type           varchar(60)  NOT NULL,
    payload        jsonb        NOT NULL,
    traceparent    varchar(64),
    criado_em      timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX outbox_criado_em ON outbox (criado_em);

CREATE TABLE evento_processado (
    consumidor    varchar(40) NOT NULL,
    evento_id     uuid        NOT NULL,
    processado_em timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (consumidor, evento_id)
);

-- Debezium reads the outbox of this database and nothing else (sections 9.1 and 20).
CREATE PUBLICATION outbox_pub FOR TABLE outbox WITH (publish = 'insert');
GRANT USAGE ON SCHEMA public TO debezium;
GRANT SELECT ON outbox TO debezium;

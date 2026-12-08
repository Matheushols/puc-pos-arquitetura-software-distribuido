-- Without a broker there is no outbox: events are delivered over HTTP after the commit.
-- Section 10.2: the events each consumer already applied. Without Redis the primary key is the only check.
CREATE TABLE evento_processado (
    consumidor    VARCHAR(40) NOT NULL,
    evento_id     UUID        NOT NULL,
    processado_em TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (consumidor, evento_id)
);

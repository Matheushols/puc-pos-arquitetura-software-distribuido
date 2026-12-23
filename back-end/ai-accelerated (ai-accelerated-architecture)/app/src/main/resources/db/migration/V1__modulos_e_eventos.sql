-- One schema per module (section 14.1). No foreign key crosses schemas: a module only keeps the id of another.
CREATE SCHEMA geracao;
CREATE SCHEMA rateio;
CREATE SCHEMA adesao;
CREATE SCHEMA compensacao;
CREATE SCHEMA modulith;

-- ADR-SOL-03: an event stays here until its listener finishes, so a failed listener is retried on restart.
CREATE TABLE modulith.event_publication
(
    id               UUID        NOT NULL PRIMARY KEY,
    listener_id      TEXT        NOT NULL,
    event_type       TEXT        NOT NULL,
    serialized_event TEXT        NOT NULL,
    publication_date TIMESTAMPTZ NOT NULL,
    completion_date  TIMESTAMPTZ
);
CREATE INDEX event_publication_serialized_event_hash_idx ON modulith.event_publication USING hash (serialized_event);
CREATE INDEX event_publication_by_completion_date_idx ON modulith.event_publication (completion_date);

-- Spring Modulith event publication registry (section 11.5): every event stays here until all its listeners
-- have processed it, so a failed listener is retried instead of losing the event.
CREATE TABLE event_publication
(
    id               UUID                     NOT NULL PRIMARY KEY,
    listener_id      TEXT                     NOT NULL,
    event_type       TEXT                     NOT NULL,
    serialized_event TEXT                     NOT NULL,
    publication_date TIMESTAMP WITH TIME ZONE NOT NULL,
    completion_date  TIMESTAMP WITH TIME ZONE
);
CREATE INDEX event_publication_serialized_event_hash_idx ON event_publication USING hash (serialized_event);
CREATE INDEX event_publication_by_completion_date_idx ON event_publication (completion_date);

GRANT USAGE ON SCHEMA modulith TO ${usuarioAplicacao};
GRANT SELECT, INSERT, UPDATE, DELETE ON event_publication TO ${usuarioAplicacao};

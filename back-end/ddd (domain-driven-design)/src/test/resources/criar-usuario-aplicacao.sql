-- The tests create the application user the same way docker/db/init does in the Compose file.
CREATE ROLE chave_app LOGIN PASSWORD 'chave_app';

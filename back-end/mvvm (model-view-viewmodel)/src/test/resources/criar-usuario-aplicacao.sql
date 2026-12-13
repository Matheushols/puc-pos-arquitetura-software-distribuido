-- The tests create the application user the same way docker/db/init does in the Compose file.
CREATE ROLE plantao_app LOGIN PASSWORD 'plantao_app';

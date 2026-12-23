CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE documento
(
    caminho  VARCHAR(200) PRIMARY KEY,
    resumo   CHAR(64)    NOT NULL,
    indexado TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Each passage can be found by meaning (vector) and by its words (tsvector). With a few hundred rows, an exact scan
-- is faster than an approximate index and never misses a neighbour.
CREATE TABLE trecho
(
    id        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    caminho   VARCHAR(200) NOT NULL REFERENCES documento ON DELETE CASCADE,
    documento VARCHAR(200) NOT NULL,
    secao     VARCHAR(200) NOT NULL,
    texto     TEXT         NOT NULL,
    vetor     VECTOR(768)  NOT NULL,
    busca     TSVECTOR     NOT NULL GENERATED ALWAYS AS (
        setweight(to_tsvector('portuguese', documento || ' ' || secao), 'A') ||
        setweight(to_tsvector('portuguese', texto), 'B')) STORED
);
CREATE INDEX trecho_busca ON trecho USING gin (busca);

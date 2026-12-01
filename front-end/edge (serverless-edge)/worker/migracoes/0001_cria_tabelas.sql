-- Exposures and conversions live in D1, not KV: KV allows 1,000 writes a day on
-- the free plan, which a single afternoon of traffic would exhaust.
CREATE TABLE exposicao (
  id          INTEGER PRIMARY KEY AUTOINCREMENT,
  flag        TEXT    NOT NULL,
  variante    TEXT    NOT NULL,
  visitante   TEXT    NOT NULL,
  pais        TEXT,
  criado_em   INTEGER NOT NULL
);

CREATE TABLE conversao (
  id          INTEGER PRIMARY KEY AUTOINCREMENT,
  flag        TEXT    NOT NULL,
  variante    TEXT    NOT NULL,
  visitante   TEXT    NOT NULL,
  plano       TEXT,
  criado_em   INTEGER NOT NULL
);

CREATE INDEX idx_exposicao_flag ON exposicao (flag, variante);
CREATE INDEX idx_conversao_flag ON conversao (flag, variante);

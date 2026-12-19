CREATE TABLE anuncio (
    id             uuid PRIMARY KEY,
    vendedor_id    uuid           NOT NULL,
    codigo_fipe    varchar(10)    NOT NULL,
    titulo         varchar(120)   NOT NULL,
    marca          varchar(40)    NOT NULL,
    modelo         varchar(60)    NOT NULL,
    preco          numeric(12, 2) NOT NULL CHECK (preco BETWEEN 5000 AND 5000000),
    ano            smallint       NOT NULL,
    quilometragem  int            NOT NULL CHECK (quilometragem >= 0),
    cambio         varchar(12)    NOT NULL,
    cidade         varchar(60)    NOT NULL,
    opcionais      text[]         NOT NULL DEFAULT '{}',
    placa_cifrada  varchar(120)   NOT NULL,
    final_placa    smallint       NOT NULL CHECK (final_placa BETWEEN 0 AND 9),
    status         varchar(12)    NOT NULL,
    visualizacoes  int            NOT NULL DEFAULT 0,
    publicado_em   timestamptz    NOT NULL
);

-- main search: active ads of a city up to a price
CREATE INDEX anuncio_busca ON anuncio (cidade, preco) WHERE status = 'ATIVO';
CREATE INDEX anuncio_recentes ON anuncio (publicado_em DESC, id DESC) WHERE status = 'ATIVO';
CREATE INDEX anuncio_do_vendedor ON anuncio (vendedor_id, publicado_em DESC, id DESC);

CREATE TABLE foto (
    id         uuid PRIMARY KEY,
    anuncio_id uuid         NOT NULL REFERENCES anuncio (id) ON DELETE CASCADE,
    ordem      smallint     NOT NULL CHECK (ordem BETWEEN 1 AND 20),
    url        varchar(400) NOT NULL,
    UNIQUE (anuncio_id, ordem)
);

CREATE TABLE historico_preco (
    id             bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    anuncio_id     uuid           NOT NULL REFERENCES anuncio (id) ON DELETE CASCADE,
    preco_anterior numeric(12, 2) NOT NULL,
    preco_novo     numeric(12, 2) NOT NULL,
    alterado_em    timestamptz    NOT NULL
);
CREATE INDEX historico_do_anuncio ON historico_preco (anuncio_id, id DESC);

CREATE TABLE outbox (
    id           bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    anuncio_id   uuid        NOT NULL,
    tipo         varchar(30) NOT NULL,
    dados        jsonb       NOT NULL,
    criado_em    timestamptz NOT NULL,
    publicado_em timestamptz
);
CREATE INDEX outbox_pendente ON outbox (id) WHERE publicado_em IS NULL;

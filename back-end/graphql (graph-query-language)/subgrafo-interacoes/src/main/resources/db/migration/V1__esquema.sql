-- Minimal copy of the ads, kept up to date by the events of the Anúncios subgraph
CREATE TABLE anuncio_ref (
    id           uuid PRIMARY KEY,
    vendedor_id  uuid           NOT NULL,
    preco_atual  numeric(12, 2) NOT NULL,
    status       varchar(12)    NOT NULL,
    encerrado_em timestamptz
);

CREATE TABLE favorito (
    comprador_id           uuid           NOT NULL,
    anuncio_id             uuid           NOT NULL,
    preco_quando_favoritou numeric(12, 2) NOT NULL,
    criado_em              timestamptz    NOT NULL,
    PRIMARY KEY (comprador_id, anuncio_id)
);
CREATE INDEX favorito_do_anuncio ON favorito (anuncio_id);

CREATE TABLE proposta (
    id                 uuid PRIMARY KEY,
    anuncio_id         uuid           NOT NULL,
    comprador_id       uuid           NOT NULL,
    valor              numeric(12, 2) NOT NULL,
    valor_contraproposta numeric(12, 2),
    status             varchar(15)    NOT NULL,
    criada_em          timestamptz    NOT NULL,
    expira_em          timestamptz    NOT NULL
);
-- RN09: one negotiation at a time per buyer and ad. A counteroffer is still the same negotiation.
CREATE UNIQUE INDEX proposta_aberta ON proposta (anuncio_id, comprador_id)
    WHERE status IN ('ABERTA', 'CONTRAPROPOSTA');
CREATE INDEX proposta_do_anuncio ON proposta (anuncio_id, criada_em DESC);
CREATE INDEX proposta_do_comprador ON proposta (comprador_id, criada_em DESC, id DESC);
CREATE INDEX proposta_a_expirar ON proposta (expira_em) WHERE status IN ('ABERTA', 'CONTRAPROPOSTA');

CREATE TABLE pergunta (
    id           uuid PRIMARY KEY,
    anuncio_id   uuid         NOT NULL,
    comprador_id uuid         NOT NULL,
    texto        varchar(500) NOT NULL,
    resposta     varchar(500),
    criada_em    timestamptz  NOT NULL
);
CREATE INDEX pergunta_do_anuncio ON pergunta (anuncio_id, criada_em DESC, id DESC);

-- Price drops to deliver. One that happens while the buyer is away waits here for the next connection.
CREATE TABLE alerta_preco (
    id             bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    comprador_id   uuid           NOT NULL,
    anuncio_id     uuid           NOT NULL,
    preco_anterior numeric(12, 2) NOT NULL,
    preco_novo     numeric(12, 2) NOT NULL,
    alterado_em    timestamptz    NOT NULL,
    entregue_em    timestamptz
);
CREATE INDEX alerta_pendente ON alerta_preco (comprador_id, id) WHERE entregue_em IS NULL;

-- The outbox may send an event twice: the second time it is ignored
CREATE TABLE evento_processado (
    evento_id     bigint PRIMARY KEY,
    processado_em timestamptz NOT NULL DEFAULT now()
);

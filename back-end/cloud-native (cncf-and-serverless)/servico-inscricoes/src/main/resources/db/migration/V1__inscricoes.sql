-- The copy of each race that this service needs, from the event of Provas.
CREATE TABLE prova (
    id               uuid PRIMARY KEY,
    nome             varchar(120) NOT NULL,
    largada          timestamptz  NOT NULL,
    abertura         timestamptz  NOT NULL,
    cancelamento_ate timestamptz  NOT NULL,
    vagas            int          NOT NULL,
    -- Section 8.3: the counter that the reservation updates atomically. It never passes the places.
    vendidas         int          NOT NULL DEFAULT 0 CHECK (vendidas BETWEEN 0 AND vagas)
);

CREATE TABLE lote (
    prova_id       uuid          NOT NULL REFERENCES prova (id),
    ordem          smallint      NOT NULL,
    nome           varchar(40)   NOT NULL,
    preco          numeric(10,2) NOT NULL,
    ate            timestamptz,
    ate_quantidade int,
    PRIMARY KEY (prova_id, ordem)
);

CREATE TABLE categoria (
    prova_id      uuid        NOT NULL REFERENCES prova (id),
    nome          varchar(40) NOT NULL,
    peito_de      int         NOT NULL,
    peito_ate     int         NOT NULL,
    proximo_peito int         NOT NULL,
    PRIMARY KEY (prova_id, nome)
);

-- Numbers given back by cancellations, used again before new ones.
CREATE TABLE numero_livre (
    prova_id  uuid        NOT NULL,
    categoria varchar(40) NOT NULL,
    numero    int         NOT NULL,
    PRIMARY KEY (prova_id, numero),
    FOREIGN KEY (prova_id, categoria) REFERENCES categoria (prova_id, nome)
);

CREATE TABLE inscricao (
    id            uuid PRIMARY KEY,
    prova_id      uuid          NOT NULL REFERENCES prova (id),
    cpf_hash      varchar(64)   NOT NULL,
    nome_cifrado  text          NOT NULL,
    nome_publico  boolean       NOT NULL,
    categoria     varchar(40)   NOT NULL,
    numero_peito  int,
    chip          varchar(30) UNIQUE,
    preco         numeric(10,2) NOT NULL,
    meio          varchar(10)   NOT NULL,
    qr_code       text,
    -- An offer from the waiting list keeps its own deadline of 2 hours (RN04).
    prazo_oferta  timestamptz,
    -- Null while the charge is not created: the 15 minutes do not run during a failure of the gateway (section 19).
    reservada_ate timestamptz,
    status        varchar(20)   NOT NULL,
    criada_em     timestamptz   NOT NULL,
    confirmada_em timestamptz
);

-- RN02: one active entry per CPF and race. An expired or cancelled one does not block a new attempt.
CREATE UNIQUE INDEX inscricao_cpf_ativo ON inscricao (prova_id, cpf_hash) WHERE status IN ('RESERVADA', 'CONFIRMADA');
CREATE UNIQUE INDEX inscricao_numero ON inscricao (prova_id, numero_peito) WHERE numero_peito IS NOT NULL;
CREATE INDEX inscricao_reserva_vencendo ON inscricao (reservada_ate) WHERE status = 'RESERVADA';
CREATE INDEX inscricao_sem_cobranca ON inscricao (criada_em) WHERE status = 'RESERVADA' AND reservada_ate IS NULL;

CREATE TABLE lista_espera (
    posicao      bigserial,
    prova_id     uuid        NOT NULL REFERENCES prova (id),
    id           uuid        NOT NULL UNIQUE,
    cpf_hash     varchar(64) NOT NULL,
    nome_cifrado text        NOT NULL,
    nome_publico boolean     NOT NULL,
    categoria    varchar(40) NOT NULL,
    meio         varchar(10) NOT NULL,
    oferta_ate   timestamptz,
    status       varchar(20) NOT NULL,
    criada_em    timestamptz NOT NULL,
    PRIMARY KEY (prova_id, posicao)
);

CREATE UNIQUE INDEX espera_cpf_ativo ON lista_espera (prova_id, cpf_hash) WHERE status IN ('EM_ESPERA', 'OFERTADA');
CREATE INDEX espera_fila ON lista_espera (prova_id, posicao) WHERE status = 'EM_ESPERA';
CREATE INDEX espera_oferta_vencendo ON lista_espera (oferta_ate) WHERE status = 'OFERTADA';

-- Outbox: an event is saved in the same transaction as the change it describes, and published after it.
CREATE TABLE saida (
    id        varchar(120) PRIMARY KEY,
    assunto   varchar(120) NOT NULL,
    dados     jsonb        NOT NULL,
    criada_em timestamptz  NOT NULL DEFAULT clock_timestamp()
);

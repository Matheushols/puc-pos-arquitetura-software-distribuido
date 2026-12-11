-- Section 8.4. The CPF only exists encrypted; the keyed hash finds the customer.
CREATE TABLE cliente (
    id            uuid PRIMARY KEY,
    cpf_hash      char(64)     NOT NULL UNIQUE,
    cpf_cifrado   varchar(200) NOT NULL,
    nome          varchar(200),
    nascimento    date,
    email         varchar(200),
    telefone      varchar(30),
    atualizado_em timestamptz  NOT NULL
);

CREATE TABLE verificacao_identidade (
    id            uuid PRIMARY KEY,
    cliente_id    uuid        NOT NULL REFERENCES cliente (id),
    resultado     varchar(10) NOT NULL,
    provedor_ref  varchar(100),
    verificada_em timestamptz NOT NULL
);

-- Documents and selfies, encrypted (section 17).
CREATE TABLE documento (
    id               uuid PRIMARY KEY,
    cliente_id       uuid        NOT NULL REFERENCES cliente (id),
    tipo             varchar(10) NOT NULL,
    conteudo_cifrado bytea       NOT NULL,
    enviado_em       timestamptz NOT NULL
);

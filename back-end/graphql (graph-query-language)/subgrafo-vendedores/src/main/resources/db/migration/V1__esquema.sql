CREATE TABLE vendedor (
    id               uuid PRIMARY KEY,
    tipo             varchar(12)  NOT NULL CHECK (tipo IN ('PARTICULAR', 'LOJISTA')),
    nome             varchar(80)  NOT NULL,
    telefone_cifrado varchar(120) NOT NULL,
    cidade           varchar(60)  NOT NULL,
    usuario_keycloak uuid         NOT NULL UNIQUE
);

CREATE TABLE avaliacao (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    vendedor_id uuid         NOT NULL REFERENCES vendedor (id),
    nota        smallint     NOT NULL CHECK (nota BETWEEN 1 AND 5),
    comentario  varchar(400)
);
CREATE INDEX avaliacao_do_vendedor ON avaliacao (vendedor_id) INCLUDE (nota);

-- RN08: each buyer counts once per seller
CREATE TABLE contato_revelado (
    vendedor_id  uuid        NOT NULL REFERENCES vendedor (id),
    comprador_id uuid        NOT NULL,
    revelado_em  timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (vendedor_id, comprador_id)
);

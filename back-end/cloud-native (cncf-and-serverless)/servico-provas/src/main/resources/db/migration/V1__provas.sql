CREATE TABLE prova (
    id                  uuid PRIMARY KEY,
    nome                varchar(120) NOT NULL,
    largada             timestamptz  NOT NULL,
    cidade              varchar(80)  NOT NULL,
    vagas               int          NOT NULL CHECK (vagas > 0),
    abertura_inscricoes timestamptz  NOT NULL,
    cancelamento_ate    timestamptz  NOT NULL,
    status              varchar(20)  NOT NULL,
    criada_em           timestamptz  NOT NULL DEFAULT now()
);

CREATE TABLE lote (
    prova_id       uuid          NOT NULL REFERENCES prova (id),
    nome           varchar(40)   NOT NULL,
    ordem          smallint      NOT NULL,
    preco          numeric(10,2) NOT NULL CHECK (preco > 0),
    ate            timestamptz,
    ate_quantidade int,
    PRIMARY KEY (prova_id, nome)
);

CREATE TABLE ponto_controle (
    prova_id    uuid        NOT NULL REFERENCES prova (id),
    codigo      varchar(20) NOT NULL,
    ordem       smallint    NOT NULL,
    distancia_m int         NOT NULL,
    PRIMARY KEY (prova_id, codigo)
);

CREATE TABLE categoria (
    prova_id  uuid        NOT NULL REFERENCES prova (id),
    nome      varchar(40) NOT NULL,
    peito_de  int         NOT NULL,
    peito_ate int         NOT NULL,
    PRIMARY KEY (prova_id, nome)
);

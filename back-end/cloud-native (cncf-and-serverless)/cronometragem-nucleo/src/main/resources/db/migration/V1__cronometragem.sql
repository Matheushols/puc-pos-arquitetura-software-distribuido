-- One database for the timing context: the processor writes passages, Resultados reads and makes them official.
CREATE TABLE prova (
    id              uuid PRIMARY KEY,
    nome            varchar(120) NOT NULL,
    cidade          varchar(80)  NOT NULL,
    largada         timestamptz  NOT NULL,
    -- The gun. Until the timer records it, the scheduled start counts.
    tiro            timestamptz,
    oficializada_em timestamptz
);

CREATE TABLE ponto_controle (
    prova_id    uuid        NOT NULL REFERENCES prova (id),
    codigo      varchar(20) NOT NULL,
    ordem       smallint    NOT NULL,
    distancia_m int         NOT NULL,
    PRIMARY KEY (prova_id, codigo)
);

CREATE TABLE participante (
    inscricao_id uuid PRIMARY KEY,
    prova_id     uuid        NOT NULL REFERENCES prova (id),
    numero_peito int         NOT NULL,
    chip         varchar(30) NOT NULL UNIQUE,
    categoria    varchar(40) NOT NULL,
    nome_cifrado text        NOT NULL,
    nome_publico boolean     NOT NULL,
    UNIQUE (prova_id, numero_peito)
);

-- RN07: one passage per mat. The earliest reading wins, whatever order the readings arrive in.
CREATE TABLE passagem (
    inscricao_id uuid        NOT NULL REFERENCES participante (inscricao_id) ON DELETE CASCADE,
    ponto        varchar(20) NOT NULL,
    instante     timestamptz NOT NULL,
    tapete_id    varchar(40) NOT NULL,
    PRIMARY KEY (inscricao_id, ponto)
);

CREATE TABLE resultado (
    inscricao_id      uuid PRIMARY KEY REFERENCES participante (inscricao_id) ON DELETE CASCADE,
    prova_id          uuid        NOT NULL,
    tempo_bruto_ms    int,
    tempo_liquido_ms  int,
    status            varchar(20) NOT NULL,
    motivo            varchar(120),
    -- RN08: what the organizer decided about a runner in "verificar".
    decisao           varchar(20),
    posicao_geral     int,
    posicao_categoria int,
    atualizado_em     timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX resultado_classificacao ON resultado (prova_id, status, tempo_bruto_ms);

-- Section 19: a chip the race does not know, kept for the timer.
CREATE TABLE leitura_orfa (
    id          bigserial PRIMARY KEY,
    prova_id    uuid        NOT NULL,
    chip        varchar(30) NOT NULL,
    ponto       varchar(20) NOT NULL,
    instante    timestamptz NOT NULL,
    tapete_id   varchar(40) NOT NULL,
    recebida_em timestamptz NOT NULL DEFAULT now()
);

-- One certificate per official result, sent to the broker by Resultados (outbox).
CREATE TABLE certificado_pendente (
    inscricao_id uuid PRIMARY KEY REFERENCES resultado (inscricao_id) ON DELETE CASCADE,
    criado_em    timestamptz NOT NULL DEFAULT now(),
    enviado_em   timestamptz
);

CREATE INDEX certificado_a_enviar ON certificado_pendente (criado_em) WHERE enviado_em IS NULL;

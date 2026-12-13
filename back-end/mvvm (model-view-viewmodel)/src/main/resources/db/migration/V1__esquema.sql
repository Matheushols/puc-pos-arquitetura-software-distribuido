-- Section 8.4: the persisted entities.

CREATE TABLE usuario (
    id         uuid PRIMARY KEY,
    login      varchar(40)  NOT NULL UNIQUE,
    nome       varchar(80)  NOT NULL,
    perfil     varchar(20)  NOT NULL CHECK (perfil IN ('RECEPCAO', 'ENFERMEIRO', 'MEDICO', 'COORDENADOR', 'TV')),
    senha_hash varchar(100)
);

-- Name and CPF are stored encrypted; the CPF hash (HMAC) is what a search by CPF compares.
CREATE TABLE paciente (
    id           uuid PRIMARY KEY,
    nome_cifrado varchar(400) NOT NULL,
    nome_social  varchar(80),
    nascimento   date,
    cpf_cifrado  varchar(200),
    cpf_hash     varchar(64) UNIQUE,
    cns          varchar(15)
);

CREATE TABLE consultorio (
    id                uuid PRIMARY KEY,
    nome              varchar(40) NOT NULL UNIQUE,
    estado            varchar(20) NOT NULL CHECK (estado IN ('LIVRE', 'OCUPADO', 'FECHADO', 'DESLOCADO')),
    -- Unique when filled: a patient never occupies two rooms (NULLs do not collide in PostgreSQL).
    atendimento_atual uuid UNIQUE,
    versao            bigint NOT NULL DEFAULT 0
);

CREATE TABLE atendimento (
    id                 uuid PRIMARY KEY,
    paciente_id        uuid        NOT NULL REFERENCES paciente (id),
    senha              varchar(6)  NOT NULL,
    data_plantao       date        NOT NULL,
    chegada            timestamptz NOT NULL,
    cor                varchar(10) CHECK (cor IN ('VERMELHO', 'LARANJA', 'AMARELO', 'VERDE', 'AZUL')),
    entrada_na_cor     timestamptz,
    status             varchar(20) NOT NULL CHECK (status IN ('AGUARDANDO_TRIAGEM', 'AGUARDANDO',
                           'SALA_DE_EMERGENCIA', 'CHAMADO', 'EM_ATENDIMENTO', 'ENCERRADO', 'EVASAO')),
    consultorio_id     uuid REFERENCES consultorio (id),
    chamado_em         timestamptz,
    ultima_chamada_em  timestamptz,
    tentativas_chamada integer    NOT NULL DEFAULT 0,
    reavaliado_em      timestamptz,
    desfecho           varchar(20) CHECK (desfecho IN ('ALTA', 'INTERNACAO', 'TRANSFERENCIA', 'EVASAO')),
    encerrado_em       timestamptz,
    versao             bigint      NOT NULL DEFAULT 0,
    -- The ticket number restarts every day.
    CONSTRAINT atendimento_senha_do_dia UNIQUE (data_plantao, senha)
);

ALTER TABLE consultorio
    ADD CONSTRAINT consultorio_atendimento_atual_fk FOREIGN KEY (atendimento_atual) REFERENCES atendimento (id);

CREATE INDEX atendimento_status_idx ON atendimento (status);

CREATE TABLE triagem (
    id               uuid PRIMARY KEY,
    atendimento_id   uuid         NOT NULL UNIQUE REFERENCES atendimento (id),
    queixa_principal varchar(200) NOT NULL,
    pa_sistolica     integer,
    pa_diastolica    integer,
    fc               integer,
    saturacao        integer,
    temperatura      numeric(3, 1),
    dor              integer,
    cor              varchar(10)  NOT NULL,
    enfermeiro       varchar(80)  NOT NULL,
    concluida_em     timestamptz  NOT NULL
);

CREATE TABLE reclassificacao (
    id             uuid PRIMARY KEY,
    atendimento_id uuid         NOT NULL REFERENCES atendimento (id),
    cor_de         varchar(10)  NOT NULL,
    cor_para       varchar(10)  NOT NULL,
    justificativa  varchar(300) NOT NULL,
    enfermeiro     varchar(80)  NOT NULL,
    em             timestamptz  NOT NULL
);

CREATE INDEX reclassificacao_atendimento_idx ON reclassificacao (atendimento_id);

CREATE TABLE chamada (
    id                   uuid PRIMARY KEY,
    atendimento_id       uuid        NOT NULL REFERENCES atendimento (id),
    consultorio_id       uuid        NOT NULL REFERENCES consultorio (id),
    tentativa            integer    NOT NULL,
    motivo_fora_da_ordem varchar(200),
    medico               varchar(80) NOT NULL,
    em                   timestamptz NOT NULL
);

CREATE INDEX chamada_em_idx ON chamada (em DESC);

CREATE TABLE evento_auditoria (
    id             bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    atendimento_id uuid REFERENCES atendimento (id),
    usuario_id     uuid REFERENCES usuario (id),
    acao           varchar(40) NOT NULL,
    detalhe        jsonb       NOT NULL DEFAULT '{}'::jsonb,
    em             timestamptz NOT NULL
);

CREATE INDEX evento_auditoria_atendimento_idx ON evento_auditoria (atendimento_id);

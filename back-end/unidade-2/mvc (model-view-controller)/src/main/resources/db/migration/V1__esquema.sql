-- Section 8.3: persisted entities. Instants are timestamptz (UTC); journeys are local times in the salon's time zone.

CREATE TABLE salao (
    id                      BIGSERIAL PRIMARY KEY,
    slug                    VARCHAR(40)  NOT NULL UNIQUE,
    nome                    VARCHAR(120) NOT NULL,
    fuso                    VARCHAR(40)  NOT NULL,
    antecedencia_minima_min INT          NOT NULL DEFAULT 60,
    janela_dias             INT          NOT NULL DEFAULT 30
);

CREATE TABLE servico (
    id          BIGSERIAL PRIMARY KEY,
    salao_id    BIGINT        NOT NULL REFERENCES salao (id),
    nome        VARCHAR(80)   NOT NULL,
    duracao_min INT           NOT NULL CHECK (duracao_min > 0 AND duracao_min % 10 = 0),
    preco       NUMERIC(10,2) NOT NULL CHECK (preco >= 0),
    ativo       BOOLEAN       NOT NULL DEFAULT TRUE
);

CREATE TABLE profissional (
    id                   BIGSERIAL PRIMARY KEY,
    salao_id             BIGINT       NOT NULL REFERENCES salao (id),
    nome                 VARCHAR(80)  NOT NULL,
    percentual_comissao  NUMERIC(5,2) NOT NULL CHECK (percentual_comissao BETWEEN 0 AND 100),
    ativo                BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE profissional_servico (
    profissional_id BIGINT NOT NULL REFERENCES profissional (id),
    servico_id      BIGINT NOT NULL REFERENCES servico (id),
    PRIMARY KEY (profissional_id, servico_id)
);

CREATE TABLE jornada (
    id              BIGSERIAL PRIMARY KEY,
    profissional_id BIGINT   NOT NULL REFERENCES profissional (id),
    dia_semana      SMALLINT NOT NULL CHECK (dia_semana BETWEEN 1 AND 7),
    inicio          TIME     NOT NULL,
    fim             TIME     NOT NULL,
    pausa_inicio    TIME,
    pausa_fim       TIME,
    UNIQUE (profissional_id, dia_semana),
    CHECK (inicio < fim),
    CHECK ((pausa_inicio IS NULL) = (pausa_fim IS NULL)),
    CHECK (pausa_inicio IS NULL OR (inicio <= pausa_inicio AND pausa_inicio < pausa_fim AND pausa_fim <= fim))
);

CREATE TABLE bloqueio (
    id              BIGSERIAL PRIMARY KEY,
    profissional_id BIGINT       NOT NULL REFERENCES profissional (id),
    inicio          TIMESTAMPTZ  NOT NULL,
    fim             TIMESTAMPTZ  NOT NULL,
    motivo          VARCHAR(120) NOT NULL,
    CHECK (inicio < fim)
);

CREATE TABLE cliente (
    id       BIGSERIAL PRIMARY KEY,
    salao_id BIGINT       NOT NULL REFERENCES salao (id),
    nome     VARCHAR(80)  NOT NULL,
    email    VARCHAR(160) NOT NULL,
    telefone VARCHAR(20)  NOT NULL,
    UNIQUE (salao_id, email)
);

CREATE TABLE agendamento (
    id                  BIGSERIAL PRIMARY KEY,
    profissional_id     BIGINT        NOT NULL REFERENCES profissional (id),
    servico_id          BIGINT        NOT NULL REFERENCES servico (id),
    cliente_id          BIGINT        NOT NULL REFERENCES cliente (id),
    inicio              TIMESTAMPTZ   NOT NULL,
    fim                 TIMESTAMPTZ   NOT NULL,
    preco               NUMERIC(10,2) NOT NULL,
    sinal               NUMERIC(10,2) NOT NULL DEFAULT 0,
    status              VARCHAR(20)   NOT NULL,
    token_cancelamento  VARCHAR(32)   NOT NULL UNIQUE,
    criado_em           TIMESTAMPTZ   NOT NULL,
    lembrete_enviado_em TIMESTAMPTZ,
    versao              BIGINT        NOT NULL DEFAULT 0,
    CHECK (inicio < fim),
    CHECK (status IN ('AGUARDANDO_SINAL', 'CONFIRMADO', 'CONCLUIDO', 'CANCELADO', 'FALTA', 'EXPIRADO'))
);

CREATE INDEX agendamento_profissional_inicio ON agendamento (profissional_id, inicio);
CREATE INDEX agendamento_cliente_status ON agendamento (cliente_id, status);
CREATE INDEX agendamento_aguardando_sinal ON agendamento (criado_em) WHERE status = 'AGUARDANDO_SINAL';

CREATE TABLE pagamento_sinal (
    id             BIGSERIAL PRIMARY KEY,
    agendamento_id BIGINT        NOT NULL UNIQUE REFERENCES agendamento (id),
    valor          NUMERIC(10,2) NOT NULL,
    id_pix         VARCHAR(40)   NOT NULL UNIQUE,
    status         VARCHAR(20)   NOT NULL CHECK (status IN ('PENDENTE', 'PAGO')),
    pago_em        TIMESTAMPTZ
);

CREATE TABLE usuario_painel (
    id              BIGSERIAL PRIMARY KEY,
    salao_id        BIGINT       NOT NULL REFERENCES salao (id),
    profissional_id BIGINT       REFERENCES profissional (id),
    email           VARCHAR(160) NOT NULL UNIQUE,
    senha_hash      VARCHAR(100),
    perfil          VARCHAR(20)  NOT NULL CHECK (perfil IN ('GERENTE', 'PROFISSIONAL')),
    CHECK (perfil = 'GERENTE' OR profissional_id IS NOT NULL)
);

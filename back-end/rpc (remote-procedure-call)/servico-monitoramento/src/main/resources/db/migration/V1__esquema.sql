-- Monitoramento owns fences, alerts and driving time (section 8.5). Vehicles and drivers belong to
-- Ingestao: they are referenced by id, without foreign keys across the services' schemas.

CREATE TABLE cerca_rota (
    id               uuid                        PRIMARY KEY,
    nome             varchar(120)                NOT NULL UNIQUE,
    veiculo_id       integer                     NOT NULL,
    trajeto          geography(LineString, 4326) NOT NULL,
    metade_largura_m integer                     NOT NULL CHECK (metade_largura_m > 0),
    ativa            boolean                     NOT NULL DEFAULT true,
    criada_por       varchar(64)                 NOT NULL,
    criada_em        timestamptz                 NOT NULL
);
-- One active route fence per vehicle (VEICULO 1 -> 0..1 CercaRota).
CREATE UNIQUE INDEX cerca_rota_ativa_do_veiculo ON cerca_rota (veiculo_id) WHERE ativa;
CREATE INDEX cerca_rota_trajeto ON cerca_rota USING gist (trajeto);

CREATE TABLE cerca_area (
    id         uuid                     PRIMARY KEY,
    nome       varchar(120)             NOT NULL UNIQUE,
    tipo       varchar(10)              NOT NULL CHECK (tipo IN ('RISCO', 'BASE')),
    area       geography(Polygon, 4326) NOT NULL,
    ativa      boolean                  NOT NULL DEFAULT true,
    criada_por varchar(64)              NOT NULL,
    criada_em  timestamptz              NOT NULL
);
CREATE INDEX cerca_area_area ON cerca_area USING gist (area);

CREATE TABLE alerta (
    id                 uuid         PRIMARY KEY,
    veiculo_id         integer      NOT NULL,
    cerca_area_id      uuid         REFERENCES cerca_area (id),
    tipo               varchar(30)  NOT NULL,
    severidade         varchar(10)  NOT NULL,
    status             varchar(12)  NOT NULL CHECK (status IN ('ABERTO', 'RECONHECIDO', 'RESOLVIDO')),
    instante           timestamptz  NOT NULL,
    descricao          varchar(300) NOT NULL,
    restante_jornada_s integer      NOT NULL DEFAULT 0,
    reconhecido_em     timestamptz,
    reconhecido_por    varchar(64),
    resolvido_em       timestamptz
);
CREATE INDEX alerta_nao_resolvido ON alerta (veiculo_id, tipo) WHERE status <> 'RESOLVIDO';

-- RN07: BASE areas record arrival and departure.
CREATE TABLE passagem_base (
    veiculo_id    integer     NOT NULL,
    cerca_area_id uuid        NOT NULL REFERENCES cerca_area (id),
    sentido       varchar(8)  NOT NULL CHECK (sentido IN ('CHEGADA', 'SAIDA')),
    instante      timestamptz NOT NULL,
    PRIMARY KEY (veiculo_id, cerca_area_id, instante, sentido)
);

-- RN08: daily totals per driver, in the time zone of the operation.
CREATE TABLE jornada_dia (
    motorista_id       bigint      NOT NULL,
    dia                date        NOT NULL,
    direcao_continua_s integer     NOT NULL,
    direcao_total_s    integer     NOT NULL,
    pausas_s           integer     NOT NULL,
    atualizada_em      timestamptz NOT NULL,
    PRIMARY KEY (motorista_id, dia)
);

-- Running state of the driving-time rule, so a restart does not reset the counter.
CREATE TABLE jornada_estado (
    motorista_id       bigint      PRIMARY KEY,
    direcao_continua_s integer     NOT NULL,
    ultima_posicao     timestamptz NOT NULL,
    ultima_velocidade  integer     NOT NULL,
    parado_desde       timestamptz,
    aviso_emitido      boolean     NOT NULL,
    limite_emitido     boolean     NOT NULL
);

-- Running state of the fence rules per vehicle; ultimo_instante skips positions already evaluated.
CREATE TABLE avaliacao_veiculo (
    veiculo_id      integer     PRIMARY KEY,
    ultimo_instante timestamptz NOT NULL,
    ultima_ignicao  boolean     NOT NULL,
    fora_seguidas   integer     NOT NULL,
    em_desvio       boolean     NOT NULL,
    areas_dentro    uuid[]      NOT NULL
);

-- Where to resume AcompanharFrota (PedidoFrota.desde_ms) after a restart (section 12.1).
CREATE TABLE cursor_frota (
    id       smallint PRIMARY KEY CHECK (id = 1),
    desde_ms bigint   NOT NULL
);
INSERT INTO cursor_frota (id, desde_ms) VALUES (1, 0);

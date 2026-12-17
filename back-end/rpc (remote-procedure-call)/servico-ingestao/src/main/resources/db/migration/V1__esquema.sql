-- Ingestao owns the fleet register and the positions (section 8.5).
-- PostGIS lives in the public schema (docker/db/init/01_postgis.sql); the search_path includes it.

CREATE TABLE motorista (
    id           bigint       PRIMARY KEY,
    nome_cifrado varchar(512) NOT NULL,
    cnh_hash     varchar(64)  NOT NULL UNIQUE
);

CREATE TABLE veiculo (
    id              integer     PRIMARY KEY,
    placa           varchar(8)  NOT NULL UNIQUE,
    descricao       varchar(120) NOT NULL,
    motorista_atual bigint      REFERENCES motorista (id),
    certificado_cn  varchar(64) NOT NULL UNIQUE
);

-- RN02: one position per (vehicle, instant); repeated ones are discarded by ON CONFLICT DO NOTHING.
-- Partitioned by month: about 28 million rows a month with 300 trucks (section 11.3).
CREATE TABLE posicao (
    veiculo_id     integer                NOT NULL REFERENCES veiculo (id),
    instante       timestamptz            NOT NULL,
    local          geography(Point, 4326) NOT NULL,
    velocidade_kmh smallint               NOT NULL,
    rumo_graus     smallint               NOT NULL,
    ignicao        boolean                NOT NULL,
    odometro_m     bigint                 NOT NULL,
    recebida_em    timestamptz            NOT NULL,
    PRIMARY KEY (veiculo_id, instante)
) PARTITION BY RANGE (instante);

-- Positions outside the monthly partitions (very late ones, clocks out of order) are not lost.
CREATE TABLE posicao_fora_de_periodo PARTITION OF posicao DEFAULT;

-- AcompanharFrota resumes by reception time (PedidoFrota.desde_ms).
CREATE INDEX posicao_recebida_em ON posicao (recebida_em);

-- Creates the partition of the month that contains the given day, if it is missing.
CREATE FUNCTION garantir_particao_do_mes(dia date) RETURNS text
LANGUAGE plpgsql AS $$
DECLARE
    inicio date := date_trunc('month', dia)::date;
    nome   text := 'posicao_' || to_char(inicio, 'YYYY_MM');
BEGIN
    IF to_regclass(nome) IS NULL THEN
        EXECUTE format('CREATE TABLE %I PARTITION OF posicao FOR VALUES FROM (%L) TO (%L)',
                       nome, inicio, (inicio + interval '1 month')::date);
    END IF;
    RETURN nome;
END;
$$;

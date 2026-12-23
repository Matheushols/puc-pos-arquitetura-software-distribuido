-- A quota is versioned: each row holds from its cycle on, until a later row of the same unit replaces it.
-- Leaving the cooperative is a row with percentage zero.
CREATE TABLE rateio.cota
(
    usina_id      UUID          NOT NULL,
    numero_uc     VARCHAR(30)   NOT NULL,
    vigente_desde DATE          NOT NULL CHECK (extract(day FROM vigente_desde) = 1),
    percentual    NUMERIC(5, 2) NOT NULL CHECK (percentual BETWEEN 0 AND 100),
    PRIMARY KEY (usina_id, numero_uc, vigente_desde)
);
CREATE INDEX cota_por_unidade ON rateio.cota (numero_uc, vigente_desde);

CREATE TABLE rateio.lista_rateio
(
    usina_id     UUID        NOT NULL,
    ciclo        CHAR(7)     NOT NULL,
    arquivo      TEXT        NOT NULL,
    arquivo_hash CHAR(64)    NOT NULL,
    unidades     INTEGER     NOT NULL,
    gerada_em    TIMESTAMPTZ NOT NULL,
    enviada_em   TIMESTAMPTZ,
    PRIMARY KEY (usina_id, ciclo)
);

-- The percentages in force in a cycle, one row per unit.
CREATE FUNCTION rateio.cotas_em(usina UUID, ciclo DATE)
    RETURNS TABLE (numero_uc VARCHAR, percentual NUMERIC, vigente_desde DATE)
    LANGUAGE sql STABLE AS
$$
SELECT v.numero_uc, v.percentual, v.vigente_desde
FROM (SELECT DISTINCT ON (c.numero_uc) c.numero_uc, c.percentual, c.vigente_desde
      FROM rateio.cota c
      WHERE c.usina_id = usina AND c.vigente_desde <= ciclo
      ORDER BY c.numero_uc, c.vigente_desde DESC) v
WHERE v.percentual > 0
$$;

-- The largest total of the plant from a cycle on: a new quota has to fit in every cycle ahead.
CREATE FUNCTION rateio.maior_soma_desde(usina UUID, inicio DATE)
    RETURNS NUMERIC
    LANGUAGE sql STABLE AS
$$
SELECT coalesce(max(total), 0)
FROM (SELECT DISTINCT greatest(c.vigente_desde, inicio) AS ciclo FROM rateio.cota c WHERE c.usina_id = usina) ciclos
         CROSS JOIN LATERAL (SELECT sum(v.percentual) AS total FROM rateio.cotas_em(usina, ciclos.ciclo) v) soma
$$;

-- RN02, whatever path the row came by. One check per statement; the lock keeps two approvals of the same plant
-- from each seeing only half of the picture.
CREATE FUNCTION rateio.conferir_soma_das_cotas() RETURNS trigger
    LANGUAGE plpgsql AS
$$
DECLARE
    alterada RECORD;
BEGIN
    FOR alterada IN SELECT usina_id, min(vigente_desde) AS inicio FROM novas GROUP BY usina_id ORDER BY usina_id
        LOOP
            PERFORM pg_advisory_xact_lock(hashtextextended(alterada.usina_id::text, 0));
            IF rateio.maior_soma_desde(alterada.usina_id, alterada.inicio) > 100 THEN
                RAISE EXCEPTION 'A soma das cotas da usina % passa de 100%%', alterada.usina_id
                    USING ERRCODE = 'check_violation', CONSTRAINT = 'cota_soma_ate_100';
            END IF;
        END LOOP;
    RETURN NULL;
END
$$;

CREATE TRIGGER cota_soma_na_inclusao AFTER INSERT ON rateio.cota
    REFERENCING NEW TABLE AS novas FOR EACH STATEMENT EXECUTE FUNCTION rateio.conferir_soma_das_cotas();
CREATE TRIGGER cota_soma_na_alteracao AFTER UPDATE ON rateio.cota
    REFERENCING NEW TABLE AS novas FOR EACH STATEMENT EXECUTE FUNCTION rateio.conferir_soma_das_cotas();

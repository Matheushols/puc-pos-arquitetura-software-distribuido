-- ADR-SOL-02: the monthly calculation in SQL, in batch. ComparacaoComReferenciaIT compares these functions with an
-- implementation in Java for a thousand generated cases.

-- UC06, step 3: tariff minus the part of Fio B that is not compensated in the year (RN06).
-- Missing data gives NULL, never a guess: the closing refuses to go on.
CREATE FUNCTION compensacao.valor_por_kwh(p_distribuidora VARCHAR, p_conexao DATE, p_mes CHAR(7))
    RETURNS NUMERIC
    LANGUAGE sql STABLE AS
$$
WITH mes AS (SELECT to_date(p_mes, 'YYYY-MM')                              AS inicio,
                    (to_date(p_mes, 'YYYY-MM') + INTERVAL '1 month')::date AS fim),
     dias AS (SELECT dia::date
              FROM mes, generate_series(inicio, fim - 1, INTERVAL '1 day') dia
              WHERE (SELECT regra FROM compensacao.regra_de_vigencia WHERE distribuidora = p_distribuidora)
                        = 'PROPORCIONAL_AOS_DIAS'
                 OR dia::date = inicio),
     tarifa AS (SELECT avg(t.total_por_kwh) AS total, avg(t.fio_b_por_kwh) AS fio_b,
                       count(*) = (SELECT count(*) FROM dias) AS completa
                FROM dias
                         CROSS JOIN LATERAL (SELECT v.total_por_kwh, v.fio_b_por_kwh
                                             FROM compensacao.tarifa_vigencia v
                                             WHERE v.distribuidora = p_distribuidora AND v.vigente_desde <= dias.dia
                                             ORDER BY v.vigente_desde DESC
                                             LIMIT 1) t),
     transicao AS (SELECT CASE
                              WHEN p_conexao <= m.conectada_apos THEN 0
                              ELSE (SELECT f.percentual_nao_compensado
                                    FROM compensacao.transicao_fio_b f
                                    WHERE f.ano = extract(year FROM mes.inicio)::int)
                              END AS percentual
                   FROM mes, compensacao.marco_da_transicao m)
SELECT CASE WHEN tarifa.completa THEN round(tarifa.total - tarifa.fio_b * transicao.percentual / 100, 6) END
FROM tarifa, transicao
WHERE EXISTS (SELECT 1 FROM compensacao.regra_de_vigencia WHERE distribuidora = p_distribuidora)
$$;

CREATE FUNCTION compensacao.desconto_em(p_mes CHAR(7))
    RETURNS NUMERIC
    LANGUAGE sql STABLE AS
$$
SELECT percentual
FROM compensacao.desconto_da_assinatura
WHERE vigente_desde <= to_date(p_mes, 'YYYY-MM')
ORDER BY vigente_desde DESC
LIMIT 1
$$;

-- RN07 and T06: round() of NUMERIC rounds half away from zero, which is "half up" for money. The same call over
-- DOUBLE PRECISION would round half to even: every column here has to stay NUMERIC.
CREATE FUNCTION compensacao.economia(p_compensado NUMERIC, p_valor_por_kwh NUMERIC)
    RETURNS NUMERIC
    LANGUAGE sql IMMUTABLE AS
$$
SELECT round(p_compensado * p_valor_por_kwh, 2)
$$;

CREATE FUNCTION compensacao.assinatura(p_economia NUMERIC, p_desconto NUMERIC)
    RETURNS NUMERIC
    LANGUAGE sql IMMUTABLE AS
$$
SELECT round(p_economia * (100 - p_desconto) / 100, 2)
$$;

-- The units of a plant in a month: those of the last list whose cycle had already begun (RN04).
CREATE FUNCTION compensacao.participantes_em(p_usina UUID, p_mes CHAR(7))
    RETURNS TABLE (numero_uc VARCHAR, percentual NUMERIC)
    LANGUAGE sql STABLE AS
$$
SELECT p.numero_uc, p.percentual
FROM compensacao.participante p
WHERE p.usina_id = p_usina
  AND p.ciclo = (SELECT max(u.ciclo) FROM compensacao.participante u WHERE u.usina_id = p_usina AND u.ciclo <= p_mes)
$$;

{{ config(
  tags=['operacional'],
  meta={'troca': 'tudo'},
  post_hook="{{ exigir('bicicletas_agora >= 0 AND alerta IS NOT NULL AND (NOT alerta OR vazia_em IS NOT NULL)') }}"
) }}

{# RN09: bicycles now + (average returns - average withdrawals per minute) x minutes, with the averages of the last 8 weeks
   on the same weekday and in the same 30 minutes. RN10: alert when it reaches zero in less than 30 minutes. #}
WITH faixa AS (
  SELECT
    {{ agora() }} AS agora,
    time_bucket(INTERVAL 30 MINUTE, {{ local(agora()) }}) AS inicio
),

semanas AS (
  SELECT inicio - to_days(CAST(7 * n AS INTEGER)) AS de, inicio - to_days(CAST(7 * n AS INTEGER)) + INTERVAL 30 MINUTE AS ate
  FROM faixa, range(1, {{ var('semanas_da_previsao') }} + 1) AS semanas(n)
),

viagens AS (
  SELECT estacao_origem, estacao_destino, tipo_fim, {{ local('inicio') }} AS inicio, {{ local('fim') }} AS fim
  FROM {{ ref('viagens') }}
  WHERE dia >= CAST({{ local(agora()) }} AS DATE) - {{ 7 * var('semanas_da_previsao') + 1 }}
),

movimentos AS (
  SELECT v.estacao_origem AS estacao_id, s.de, 1 AS retiradas, 0 AS devolucoes
  FROM viagens AS v JOIN semanas AS s ON v.inicio >= s.de AND v.inicio < s.ate
  UNION ALL
  SELECT v.estacao_destino, s.de, 0, 1
  FROM viagens AS v JOIN semanas AS s ON v.fim >= s.de AND v.fim < s.ate
  WHERE v.tipo_fim = 'FINALIZADA'
),

-- Weeks before the platform existed must not lower the average.
historico AS (SELECT count(DISTINCT de) AS semanas FROM movimentos),

medias AS (
  SELECT
    estacao_id,
    sum(retiradas) / (30.0 * any_value(h.semanas)) AS retiradas_por_minuto,
    sum(devolucoes) / (30.0 * any_value(h.semanas)) AS devolucoes_por_minuto
  FROM movimentos, historico AS h
  GROUP BY estacao_id
),

estados AS (
  SELECT estacao_id, max(instante) AS estado_em, arg_max(bicicletas, instante) AS bicicletas, arg_max(vagas, instante) AS vagas
  FROM {{ ref('estado_estacoes') }}
  WHERE dia >= CAST({{ local(agora()) }} AS DATE) - 1 AND instante <= {{ agora() }}
  GROUP BY estacao_id
),

saldos AS (
  SELECT
    e.*,
    f.agora,
    coalesce(m.retiradas_por_minuto, 0) AS retiradas_por_minuto,
    coalesce(m.devolucoes_por_minuto, 0) AS devolucoes_por_minuto,
    coalesce(m.devolucoes_por_minuto - m.retiradas_por_minuto, 0) AS saldo_por_minuto
  FROM estados AS e CROSS JOIN faixa AS f LEFT JOIN medias AS m USING (estacao_id)
),

previsoes AS (
  SELECT
    *,
    CASE WHEN bicicletas = 0 THEN 0 WHEN saldo_por_minuto < 0 THEN bicicletas / -saldo_por_minuto END AS minutos_ate_vazia
  FROM saldos
)

SELECT
  p.estacao_id,
  c.slug,
  c.nome,
  c.bairro,
  p.agora AS calculada_em,
  p.estado_em,
  p.bicicletas AS bicicletas_agora,
  p.vagas AS vagas_agora,
  p.retiradas_por_minuto,
  p.devolucoes_por_minuto,
  p.saldo_por_minuto,
  least(greatest(p.bicicletas + 60 * p.saldo_por_minuto, 0), p.bicicletas + p.vagas) AS bicicletas_em_60_min,
  p.minutos_ate_vazia,
  -- The forecast covers the next 60 minutes.
  CASE WHEN p.minutos_ate_vazia <= 60 THEN p.agora + to_seconds(60 * p.minutos_ate_vazia) END AS vazia_em,
  coalesce(p.minutos_ate_vazia < 30, false) AS alerta,
  {{ execucao() }} AS atualizado_em
FROM previsoes AS p
JOIN {{ ref('estacoes') }} AS c USING (estacao_id)

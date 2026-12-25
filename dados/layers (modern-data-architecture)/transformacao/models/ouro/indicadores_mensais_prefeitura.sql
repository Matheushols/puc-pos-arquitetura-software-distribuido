{{ config(
  tags=['mensal'],
  unique_key='mes',
  meta={'troca': 'chave'},
  post_hook=[
    "{{ exigir('viagens >= ' ~ var('viagens_minimas_por_grupo')) }}",
    {"sql": "{{ entregar_prefeitura() }}", "transaction": false}
  ]
) }}

{# Only closed months, and only groups with at least 10 trips: a smaller one could point to a person. #}
WITH mes_atual AS (SELECT date_trunc('month', CAST({{ local(agora()) }} AS DATE)) AS inicio),

viagens AS (
  SELECT v.*, strftime(v.dia, '%Y-%m') AS mes, hour({{ local('v.inicio') }}) AS hora
  FROM {{ ref('viagens') }} AS v, mes_atual AS m
  WHERE v.tipo_fim IS NOT NULL AND v.dia < m.inicio
  {% if tem_janela() %}
    AND v.dia >= date_trunc('month', DATE '{{ var('desde') }}') AND v.dia <= last_day(DATE '{{ var('ate') }}')
  {% elif is_incremental() %}
    AND v.dia >= m.inicio - INTERVAL 1 MONTH
  {% endif %}
)

SELECT
  v.mes,
  e.bairro,
  CASE
    WHEN v.hora < 6 THEN '00-06' WHEN v.hora < 9 THEN '06-09' WHEN v.hora < 12 THEN '09-12'
    WHEN v.hora < 16 THEN '12-16' WHEN v.hora < 19 THEN '16-19' ELSE '19-24'
  END AS faixa_horaria,
  CAST(count(*) AS INTEGER) AS viagens,
  round(sum(v.distancia_km), 1) AS km_pedalados,
  round(sum(v.distancia_km) * {{ var('co2_kg_por_km') }}, 1) AS co2_evitado_kg,
  {{ execucao() }} AS atualizado_em
FROM viagens AS v
JOIN {{ ref('estacoes') }} AS e ON e.estacao_id = v.estacao_origem
GROUP BY ALL
HAVING count(*) >= {{ var('viagens_minimas_por_grupo') }}

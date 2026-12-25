{{ config(partitioned_by='dia', unique_key='viagem_id', meta={'troca': 'dia'}) }}

{# RN02: a point is invalid when it needs more than 45 km/h from the previous valid point of the trip. Comparing with the
   previous valid point, and not with any previous point, keeps the way back from a wrong position valid. #}
{% set modo = modo() %}

WITH gps AS (
  SELECT viagem_id, ocorrido_em AS instante, latitude, longitude, dia, atualizado_em
  FROM {{ ref('eventos') }}
  WHERE tipo = 'gps'
  {% if modo == 'janela' %}
    -- One more day before, for the trips that cross midnight.
    AND {{ na_janela('dia', folga_antes=1) }}
  {% elif modo == 'novidades' %}
    {% set desde = ultima_execucao() %}
    {% set primeiro_dia = valor("SELECT min(dia) - 1 FROM " ~ ref('eventos') ~ " WHERE tipo = 'gps' AND atualizado_em > " ~ desde) %}
    AND dia >= DATE '{{ primeiro_dia or '9999-12-31' }}'
    AND viagem_id IN (SELECT viagem_id FROM {{ ref('eventos') }} WHERE tipo = 'gps' AND atualizado_em > {{ desde }})
  {% endif %}
),

trajetos AS (
  SELECT viagem_id, list({'instante': instante, 'latitude': latitude, 'longitude': longitude} ORDER BY instante) AS pontos
  FROM gps
  GROUP BY viagem_id
),

-- Walks through the points in order, carrying the last valid one.
percorridos AS (
  SELECT viagem_id, unnest(list_reduce(
    pontos,
    lambda feito, p: {
      'ultimo': CASE
        WHEN feito.ultimo IS NULL
          OR {{ distancia_km('feito.ultimo.latitude', 'feito.ultimo.longitude', 'p.latitude', 'p.longitude') }}
            <= {{ var('velocidade_maxima_kmh') }} * epoch(p.instante - feito.ultimo.instante) / 3600
        THEN p ELSE feito.ultimo END,
      'saida': list_append(feito.saida, {
        'ponto': p,
        'distancia_km': {{ distancia_km('feito.ultimo.latitude', 'feito.ultimo.longitude', 'p.latitude', 'p.longitude') }},
        'segundos': epoch(p.instante - feito.ultimo.instante)
      })
    },
    {
      'ultimo': CAST(NULL AS STRUCT(instante TIMESTAMPTZ, latitude DOUBLE, longitude DOUBLE)),
      'saida': CAST([] AS STRUCT(ponto STRUCT(instante TIMESTAMPTZ, latitude DOUBLE, longitude DOUBLE), distancia_km DOUBLE, segundos DOUBLE)[])
    }
  ).saida) AS passo
  FROM trajetos
),

avaliados AS (
  SELECT
    viagem_id,
    passo.ponto.instante AS instante,
    passo.ponto.latitude AS latitude,
    passo.ponto.longitude AS longitude,
    coalesce(passo.distancia_km, 0) AS distancia_km,
    passo.distancia_km / nullif(passo.segundos / 3600, 0) AS velocidade_kmh,
    passo.distancia_km IS NULL OR passo.distancia_km <= {{ var('velocidade_maxima_kmh') }} * passo.segundos / 3600 AS valido
  FROM percorridos
)

SELECT
  *,
  CASE WHEN NOT valido THEN 'velocidade implausível' END AS motivo_invalido,
  valido AND distancia_km >= {{ var('movimento_minimo_km') }} AS em_movimento,
  {{ dia_local('instante') }} AS dia,
  {{ execucao() }} AS atualizado_em
FROM avaliados
{% if modo == 'janela' %}
WHERE {{ na_janela(dia_local('instante')) }}
{% endif %}

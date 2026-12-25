{{ config(
  tags=['operacional'],
  meta={'troca': 'tudo'},
  post_hook="{{ exigir('len(motivos) > 0') }}"
) }}

{# Bicycles with a weak battery, an overheated battery or a defect reported in the last 7 days. #}
WITH baterias AS (
  SELECT
    origem_id AS bicicleta_id,
    max(ocorrido_em) AS medida_em,
    arg_max(nivel_pct, ocorrido_em) AS bateria_pct,
    -- Null for the bicycles that do not send it. arg_max alone would skip the nulls and bring an old value.
    arg_max({'valor': temperatura_bateria_c}, ocorrido_em).valor AS temperatura_bateria_c
  FROM {{ ref('eventos') }}
  WHERE tipo = 'bateria' AND dia >= CAST({{ local(agora()) }} AS DATE) - 1
  GROUP BY origem_id
),

defeitos AS (
  SELECT bicicleta_id, max(ocorrido_em) AS relatado_em, arg_max(descricao, ocorrido_em) AS defeito
  FROM {{ ref('eventos') }}
  WHERE tipo = 'defeito' AND dia >= CAST({{ local(agora()) }} AS DATE) - 7
  GROUP BY bicicleta_id
),

avaliadas AS (
  SELECT
    b.*,
    m.bateria_pct,
    m.temperatura_bateria_c,
    m.medida_em,
    d.defeito,
    d.relatado_em,
    list_filter([
      CASE WHEN m.temperatura_bateria_c > 55 THEN 'bateria quente' END,
      CASE WHEN d.relatado_em IS NOT NULL THEN 'defeito relatado' END,
      CASE WHEN m.bateria_pct < 20 THEN 'bateria fraca' END
    ], lambda motivo: motivo IS NOT NULL) AS motivos
  FROM {{ ref('bicicletas') }} AS b
  LEFT JOIN baterias AS m USING (bicicleta_id)
  LEFT JOIN defeitos AS d USING (bicicleta_id)
)

SELECT *, {{ execucao() }} AS atualizado_em
FROM avaliadas
WHERE len(motivos) > 0

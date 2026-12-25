{{ config(
  tags=['operacional', 'noturno'],
  unique_key='viagem_id',
  meta={'troca': 'dia'},
  post_hook="{{ exigir('valor >= 0 AND minutos >= 0') }}"
) }}

{# RN07: R$ 8.00 for each 60 minutes started. RN08: subscribers do not pay the first 45 minutes of each trip. #}
WITH encerradas AS (
  SELECT *, CAST(ceil(epoch(fim - inicio) / 60) AS INTEGER) AS minutos
  FROM {{ ref('viagens') }}
  -- Without the plan, which comes from the app, the trip waits.
  WHERE fim IS NOT NULL AND plano IS NOT NULL
  {% if tem_janela() %}
    AND {{ na_janela('dia') }}
  {% elif is_incremental() %}
    AND atualizado_em > {{ ultima_execucao() }}
  {% endif %}
)

SELECT
  viagem_id,
  dia,
  tipo_fim,
  minutos,
  plano,
  CAST({{ var('tarifa_por_hora') }} * CASE plano
    WHEN 'avulso' THEN greatest(ceil(minutos / 60), 1)
    WHEN 'assinante' THEN ceil(greatest(minutos - {{ var('minutos_incluidos') }}, 0) / 60)
  END AS DECIMAL(10, 2)) AS valor,
  'tarifa-{{ var('tarifa_versao') }}/abandono-' || regra_abandono_versao AS regra_versao,
  {{ execucao() }} AS atualizado_em
FROM encerradas

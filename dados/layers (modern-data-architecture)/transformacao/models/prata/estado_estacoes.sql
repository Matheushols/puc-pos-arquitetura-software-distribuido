{{ config(partitioned_by='dia', meta={'troca': 'dia'}) }}

{% set modo = modo() %}

SELECT
  s.estacao_id,
  e.ocorrido_em AS instante,
  e.bicicletas,
  e.vagas,
  e.dia,
  {{ execucao() }} AS atualizado_em
FROM {{ ref('eventos') }} AS e
JOIN {{ ref('estacoes') }} AS s ON s.slug = e.origem_id
WHERE e.tipo = 'estado'
{% if modo == 'janela' %}
  AND {{ na_janela('e.dia') }}
{% elif modo == 'novidades' %}
  AND e.atualizado_em > {{ ultima_execucao() }}
{% endif %}

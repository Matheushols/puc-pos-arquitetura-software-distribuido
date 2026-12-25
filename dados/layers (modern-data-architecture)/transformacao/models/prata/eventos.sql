{{ config(partitioned_by='dia', meta={'troca': 'dia'}) }}

{# RN01: one row for each evento_id. RN03: the events that arrived too late wait for the nightly run. #}
{% set modo = modo() %}

WITH candidatos AS (
  SELECT * EXCLUDE (motivo_invalido, atrasado)
  FROM {{ ref('eventos_lidos') }}
  WHERE motivo_invalido IS NULL
  {% if modo == 'janela' %}
    AND {{ na_janela('dia') }}
    -- An event is never received on a day before it happened: skips the older files.
    AND recebido_em >= TIMESTAMPTZ '{{ var('desde') }} 00:00:00-03' - INTERVAL 1 DAY
  {% elif modo == 'novidades' %}
    -- The overlap costs little and covers messages received at the same instant in two microbatches.
    {% set ultimo = valor("SELECT CAST(max(recebido_em) - INTERVAL 15 MINUTE AS VARCHAR) FROM " ~ this
      ~ " WHERE dia >= CAST(" ~ agora() ~ " AS DATE) - 2") %}
    {% set novos = "recebido_em >= TIMESTAMPTZ '" ~ (ultimo or '-infinity') ~ "'" %}
    {% if var('atrasados') %}
      AND ({{ novos }} OR (atrasado AND recebido_em >= {{ agora() }} - INTERVAL 7 DAY))
    {% else %}
      AND {{ novos }} AND NOT atrasado
    {% endif %}
  {% endif %}
),

sem_repeticao AS (
  SELECT * FROM candidatos
  QUALIFY row_number() OVER (PARTITION BY evento_id ORDER BY recebido_em) = 1
)

SELECT n.*, {{ execucao() }} AS atualizado_em
FROM sem_repeticao AS n
{% if modo == 'novidades' %}
-- A repeated event has the same time as the first one, so it is enough to look at the same days.
WHERE NOT EXISTS (SELECT 1 FROM {{ this }} AS e WHERE e.evento_id = n.evento_id AND e.dia = n.dia)
{% endif %}

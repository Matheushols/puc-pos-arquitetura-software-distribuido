{{ config(unique_key='viagem_id', meta={'troca': 'dia'}) }}

{# RN04: a trip goes from the withdrawal to the return. RN05: without a return, regra_abandono says when it ended. #}
{% set modo = modo() %}
{% set regra = var('regra_abandono') | int %}

WITH eventos AS (
  SELECT * FROM {{ ref('eventos') }}
  WHERE tipo IN ('retirada', 'devolucao', 'viagem')
  {% if modo == 'janela' %}
    AND {{ na_janela('dia', folga_antes=1, folga_depois=2) }}
  {% elif modo == 'novidades' %}
    {% set desde = ultima_execucao() %}
    {% set novas = "SELECT viagem_id, dia FROM " ~ ref('eventos') ~ " WHERE viagem_id IS NOT NULL AND atualizado_em > " ~ desde
      ~ " UNION ALL SELECT viagem_id, dia FROM " ~ this ~ " WHERE fim IS NULL" %}
    {% set primeiro_dia = valor("SELECT min(dia) - 1 FROM (" ~ novas ~ ")") %}
    -- The open trips come back in every run: they may have become abandoned.
    AND dia >= DATE '{{ primeiro_dia or '9999-12-31' }}'
    AND viagem_id IN (SELECT viagem_id FROM ({{ novas }}))
  {% endif %}
),

retiradas AS (
  SELECT viagem_id, bicicleta_id, origem_id AS estacao, ocorrido_em AS inicio, dia
  FROM eventos WHERE tipo = 'retirada'
  QUALIFY row_number() OVER (PARTITION BY viagem_id ORDER BY ocorrido_em) = 1
),

devolucoes AS (
  SELECT e.viagem_id, e.origem_id AS estacao, e.ocorrido_em AS fim
  FROM eventos AS e JOIN retiradas AS r USING (viagem_id)
  WHERE e.tipo = 'devolucao' AND e.ocorrido_em >= r.inicio
  QUALIFY row_number() OVER (PARTITION BY e.viagem_id ORDER BY e.ocorrido_em) = 1
),

-- The link between the trip and the person comes from the app, already with the pseudonym.
usuarios AS (
  SELECT viagem_id, arg_max(usuario_pseudonimo, ocorrido_em) AS usuario_pseudonimo, arg_max(plano, ocorrido_em) AS plano
  FROM eventos WHERE tipo = 'viagem'
  GROUP BY viagem_id
),

percursos AS (
  SELECT
    p.viagem_id,
    max(p.instante) FILTER (p.em_movimento) AS ultimo_movimento,
    sum(p.distancia_km) FILTER (p.valido) AS distancia_km
  FROM {{ ref('pontos_gps') }} AS p
  JOIN retiradas AS r USING (viagem_id)
  WHERE p.dia >= (SELECT min(dia) FROM retiradas) AND p.instante >= r.inicio
  GROUP BY p.viagem_id
),

montadas AS (
  SELECT
    r.*,
    d.estacao AS estacao_da_devolucao,
    d.fim AS devolvida_em,
    u.usuario_pseudonimo,
    u.plano,
    coalesce(p.distancia_km, 0) AS distancia_km,
    {% if regra == 1 %}
    r.inicio + INTERVAL 3 HOUR AS fim_abandono,
    r.inicio + INTERVAL 3 HOUR AS abandonada_em
    {% elif regra == 2 %}
    coalesce(p.ultimo_movimento, r.inicio) + INTERVAL 10 MINUTE AS fim_abandono,
    coalesce(p.ultimo_movimento, r.inicio) + INTERVAL {{ var('abandono_espera_horas') }} HOUR AS abandonada_em
    {% else %}
    {{ exceptions.raise_compiler_error("regra_abandono deve ser 1 ou 2.") }}
    {% endif %}
  FROM retiradas AS r
  LEFT JOIN devolucoes AS d USING (viagem_id)
  LEFT JOIN usuarios AS u USING (viagem_id)
  LEFT JOIN percursos AS p USING (viagem_id)
)

SELECT
  m.viagem_id,
  m.bicicleta_id,
  m.usuario_pseudonimo,
  m.plano,
  o.estacao_id AS estacao_origem,
  f.estacao_id AS estacao_destino,
  m.inicio,
  CASE
    WHEN m.devolvida_em IS NOT NULL THEN m.devolvida_em
    WHEN m.abandonada_em <= {{ agora() }} THEN m.fim_abandono
  END AS fim,
  CASE
    WHEN m.devolvida_em IS NOT NULL THEN 'FINALIZADA'
    WHEN m.abandonada_em <= {{ agora() }} THEN 'ABANDONADA'
  END AS tipo_fim,
  m.distancia_km,
  {{ regra }} AS regra_abandono_versao,
  m.dia,
  {{ execucao() }} AS atualizado_em
FROM montadas AS m
LEFT JOIN {{ ref('estacoes') }} AS o ON o.slug = m.estacao
LEFT JOIN {{ ref('estacoes') }} AS f ON f.slug = m.estacao_da_devolucao
{% if modo == 'janela' %}
WHERE {{ na_janela('m.dia') }}
{% endif %}

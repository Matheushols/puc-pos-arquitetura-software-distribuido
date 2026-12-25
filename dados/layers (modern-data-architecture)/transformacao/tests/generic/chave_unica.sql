{# Looks at the keys written since this test last passed: a failure keeps blocking the gold layer until someone fixes it. #}
{% test chave_unica(model, coluna) %}
  {% set desde = ultima_execucao() %}
  {% set primeiro_dia = valor("SELECT min(dia) FROM " ~ model ~ " WHERE atualizado_em >= " ~ desde) %}
  SELECT {{ coluna }}, count(*) AS vezes
  FROM {{ model }}
  WHERE dia >= DATE '{{ primeiro_dia or '9999-12-31' }}'
    AND {{ coluna }} IN (SELECT {{ coluna }} FROM {{ model }} WHERE atualizado_em >= {{ desde }})
  GROUP BY {{ coluna }}
  HAVING count(*) > 1
{% endtest %}

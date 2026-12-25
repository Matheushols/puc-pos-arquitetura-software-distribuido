{# Every row written since this test last passed must satisfy the expression. #}
{% test regra(model, expressao) %}
  SELECT * FROM {{ model }}
  WHERE atualizado_em >= {{ ultima_execucao() }} AND ({{ expressao }}) IS NOT TRUE
{% endtest %}

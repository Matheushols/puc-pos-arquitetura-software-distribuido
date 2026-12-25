{# One CSV for each month that this run calculated, in the bucket of deliveries. #}
{% macro entregar_prefeitura() %}
  {% if execute %}
    {% for linha in run_query("SELECT DISTINCT mes FROM " ~ this ~ " WHERE atualizado_em = " ~ execucao()).rows %}
      {% do run_query("COPY (SELECT * EXCLUDE (atualizado_em) FROM " ~ this ~ " WHERE mes = '" ~ linha[0]
        ~ "' ORDER BY bairro, faixa_horaria) TO '" ~ env_var('ENTREGAS') ~ "prefeitura-" ~ linha[0] ~ ".csv' (HEADER)") %}
    {% endfor %}
  {% endif %}
{% endmacro %}

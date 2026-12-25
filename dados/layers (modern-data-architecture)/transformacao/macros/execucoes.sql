{% macro preparar_execucoes() %}
  {% if execute and flags.WHICH in ['build', 'run', 'test', 'seed'] %}
    {% do run_query("CREATE SCHEMA IF NOT EXISTS lago.plataforma") %}
    {% do run_query("CREATE TABLE IF NOT EXISTS lago.plataforma.execucoes "
      ~ "(no VARCHAR, tipo VARCHAR, status VARCHAR, falhas INTEGER, janela BOOLEAN, inicio TIMESTAMPTZ)") %}
  {% endif %}
{% endmacro %}

{% macro registrar_execucoes(results) %}
  {% if execute and flags.WHICH in ['build', 'run', 'test', 'seed'] and results %}
    {% set linhas = [] %}
    {% for r in results %}
      {% do linhas.append("('" ~ r.node.unique_id ~ "', '" ~ r.node.resource_type ~ "', '" ~ r.status ~ "', "
        ~ (r.failures or 0) ~ ", " ~ tem_janela() ~ ", " ~ execucao() ~ ")") %}
    {% endfor %}
    INSERT INTO lago.plataforma.execucoes VALUES {{ linhas | join(', ') }}
  {% endif %}
{% endmacro %}

{% macro valor(consulta) %}
  {% if not execute %}{{ return(none) }}{% endif %}
  {{ return(run_query(consulta).columns[0].values()[0]) }}
{% endmacro %}

{# The start of the last run in which this model or test succeeded. As it is a literal, DuckLake skips the older files.
   A window does not count for a model: it did not look at the days outside it. #}
{% macro ultima_execucao() -%}
  {%- set ultima = valor("SELECT CAST(max(inicio) AS VARCHAR) FROM lago.plataforma.execucoes WHERE no = '" ~ model.unique_id
    ~ "' AND (status = 'pass' OR (status = 'success' AND NOT janela))") -%}
  TIMESTAMPTZ '{{ ultima or '-infinity' }}'
{%- endmacro %}

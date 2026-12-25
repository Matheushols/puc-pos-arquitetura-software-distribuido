{#
  Incremental strategy of all the models: deletes what will be replaced and inserts the new rows, in the transaction of the model.
  Who reads sees the previous version until the commit.

  meta.troca:
    tudo    replaces the whole table
    dia     replaces the days of the window; without a window, the rows with the same unique_key in the same days
    chave   replaces the rows with the same unique_key
#}
{% macro get_incremental_trocar_sql(arg_dict) %}
  {% set destino, novas, chave = arg_dict['target_relation'], arg_dict['temp_relation'], arg_dict['unique_key'] %}
  {% set troca = config.get('meta', {}).get('troca', 'chave') %}
  {% set colunas = get_quoted_csv(arg_dict['dest_columns'] | map(attribute='name')) %}

  {% if troca == 'tudo' %}
    DELETE FROM {{ destino }};
  {% elif troca == 'dia' and tem_janela() %}
    DELETE FROM {{ destino }} WHERE {{ na_janela('dia') }};
  {% elif chave %}
    {% set dias = '' %}
    {% if troca == 'dia' %}
      {% set limites = run_query("SELECT min(dia) - 1, max(dia) + 1 FROM " ~ novas).rows[0] %}
      {% set dias = "dia BETWEEN DATE '" ~ limites[0] ~ "' AND DATE '" ~ limites[1] ~ "' AND " if limites[0] else 'false AND ' %}
    {% endif %}
    DELETE FROM {{ destino }} WHERE {{ dias }}{{ chave }} IN (SELECT {{ chave }} FROM {{ novas }});
  {% endif %}

  INSERT INTO {{ destino }} ({{ colunas }}) SELECT {{ colunas }} FROM {{ novas }};
{% endmacro %}

{# Post-hook of the gold models. It runs before the commit: when a row breaks the rule, the version is never published. #}
{% macro exigir(regra) %}
  SELECT CASE WHEN count(*) > 0 THEN error('{{ this.identifier }}: ' || count(*) || ' linhas fora da regra: {{ regra | replace("'", "''") }}') END
  FROM {{ this }} WHERE atualizado_em = {{ execucao() }} AND ({{ regra }}) IS NOT TRUE
{% endmacro %}

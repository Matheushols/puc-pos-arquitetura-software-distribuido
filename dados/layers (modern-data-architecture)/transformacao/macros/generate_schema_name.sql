{# The layers have fixed names: bronze, prata and ouro, without the prefix that dbt adds. #}
{% macro generate_schema_name(custom_schema_name, node) -%}
  {{ custom_schema_name or target.schema }}
{%- endmacro %}

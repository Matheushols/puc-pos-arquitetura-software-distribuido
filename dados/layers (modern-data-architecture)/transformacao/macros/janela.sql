{# Reprocessing with --vars '{"desde": "2027-04-10", "ate": "2027-05-09"}' replaces only those days. #}
{% macro tem_janela() %}
  {% if (var('desde', none) is none) != (var('ate', none) is none) %}
    {{ exceptions.raise_compiler_error("Informe 'desde' e 'ate' juntos.") }}
  {% endif %}
  {{ return(var('desde', none) is not none) }}
{% endmacro %}

{% macro na_janela(dia, folga_antes=0, folga_depois=0) -%}
  {{ dia }} BETWEEN DATE '{{ var('desde') }}' - {{ folga_antes }} AND DATE '{{ var('ate') }}' + {{ folga_depois }}
{%- endmacro %}

{# Overrides the macro of dbt: with a window, --full-refresh must not drop the days outside it. #}
{% macro should_full_refresh() %}
  {% if tem_janela() %}{{ return(false) }}{% endif %}
  {% set do_modelo = config.get('full_refresh') %}
  {{ return(flags.FULL_REFRESH if do_modelo is none else do_modelo) }}
{% endmacro %}

{# How the model must read its sources: 'tudo', 'janela' or 'novidades'. #}
{% macro modo() %}
  {% if tem_janela() %}{{ return('janela') }}{% endif %}
  {{ return('novidades' if is_incremental() else 'tudo') }}
{% endmacro %}

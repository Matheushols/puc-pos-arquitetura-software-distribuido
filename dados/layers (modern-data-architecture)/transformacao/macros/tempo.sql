{# The clock of the business. PEDAL_AGORA fixes an instant; RELOGIO_DESLOCAMENTO moves the clock of every service. #}
{% macro agora() -%}
  {%- if env_var('PEDAL_AGORA', '') -%}
    TIMESTAMPTZ '{{ env_var('PEDAL_AGORA') }}'
  {%- else -%}
    ({{ execucao() }} + INTERVAL {{ env_var('RELOGIO_DESLOCAMENTO', '0') | int }} SECOND)
  {%- endif -%}
{%- endmacro %}

{# The real start of this run: it orders the runs, and never the events. #}
{% macro execucao() -%}
  TIMESTAMPTZ '{{ run_started_at.isoformat() }}'
{%- endmacro %}

{% macro local(instante) -%}
  ({{ instante }} AT TIME ZONE 'America/Recife')
{%- endmacro %}

{% macro dia_local(instante) -%}
  CAST({{ local(instante) }} AS DATE)
{%- endmacro %}

{% macro registrar_inicio() %}
    {% if execute and flags.WHICH == 'build' %}
        insert into qualidade.transformacao (id) values ('{{ invocation_id }}')
    {% endif %}
{% endmacro %}

{% macro registrar_fim(resultados) %}
    {% if execute and flags.WHICH == 'build' %}
        {% set falhas = resultados | selectattr('status', 'in', ['error', 'fail', 'skipped', 'runtime error']) | list %}
        update qualidade.transformacao
        set terminada_em = clock_timestamp(), sucesso = {{ 'false' if falhas else 'true' }}
        where id = '{{ invocation_id }}'
    {% endif %}
{% endmacro %}

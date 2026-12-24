-- Indicators for transport and technical assistance. Transport loss is not a second definition of "litro coletado".
with coletado as (
    select rota_id, mes, dia, sum(volume_litros) as litros,
           count(*) as coletas, count(*) filter (where temperatura_c > 7) as coletas_quentes
    from {{ ref('prep_coletas') }}
    group by rota_id, mes, dia
)

select
    c.rota_id,
    c.mes,
    sum(c.coletas)::int as coletas,
    sum(c.coletas_quentes)::int as coletas_acima_de_7c,
    -- Only days with both measurements can be compared.
    round(100 * (1 - sum(d.volume_litros) / nullif(sum(c.litros) filter (where d.dia is not null), 0)), 2)
        as perda_transporte_pct
from coletado c
left join {{ source('operacional', 'descarga_plataforma') }} d on d.rota_id = c.rota_id and d.dia = c.dia
group by c.rota_id, c.mes

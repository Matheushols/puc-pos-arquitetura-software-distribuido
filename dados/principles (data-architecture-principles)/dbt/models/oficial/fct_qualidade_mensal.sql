-- RN06: arithmetic mean for fat and protein, geometric mean for the counts.
select
    produtor_id,
    mes_referencia as mes,
    count(*)::int as analises_validas,
    round(avg(gordura_pct), 4) as gordura_media,
    round(avg(proteina_pct), 4) as proteina_media,
    round(exp(avg(ln(ccs_mil))), 2) as ccs_geometrica,
    round(exp(avg(ln(cbt_mil))), 2) as cbt_geometrica
from {{ ref('int_amostras_validadas') }}
where usada_no_calculo
group by produtor_id, mes_referencia

select
    codigo_barras,
    analisada_em,
    gordura_pct,
    proteina_pct,
    ccs_mil::numeric as ccs_mil,
    cbt_mil::numeric as cbt_mil
from {{ source('operacional', 'analise') }}

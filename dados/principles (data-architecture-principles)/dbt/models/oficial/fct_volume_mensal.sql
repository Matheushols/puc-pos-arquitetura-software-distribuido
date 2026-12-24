-- RN07: the paid volume is the one measured at the truck.
select
    produtor_id,
    mes,
    count(*)::int as coletas,
    sum(volume_litros) as litros
from {{ ref('prep_coletas') }}
group by produtor_id, mes

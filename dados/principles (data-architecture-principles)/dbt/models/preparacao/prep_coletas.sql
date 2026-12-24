select
    c.id as coleta_id,
    c.tanque_id,
    f.id as fazenda_id,
    f.produtor_id,
    f.rota_id,
    c.instante at time zone 'America/Sao_Paulo' as instante_local,
    (c.instante at time zone 'America/Sao_Paulo')::date as dia,
    to_char(c.instante at time zone 'America/Sao_Paulo', 'YYYY-MM') as mes,
    c.volume_litros,
    c.temperatura_c
from {{ source('operacional', 'coleta') }} c
join {{ source('operacional', 'tanque') }} t on t.id = c.tanque_id
join {{ source('operacional', 'fazenda') }} f on f.id = t.fazenda_id

-- March 2027 at Geraldo's farm: 420 litres a day, 31 days. Safe to run more than once.
begin;

insert into operacional.coleta (id, tanque_id, instante, volume_litros, temperatura_c, caminhao)
select gen_random_uuid(), 1, (dia + time '06:40') at time zone 'America/Sao_Paulo', 420,
       case dia::date when '2027-03-05' then 4.1 when '2027-03-19' then 9.0 when '2027-03-22' then 3.8 else 4.0 end,
       'CAM-07'
from generate_series(timestamp '2027-03-01', timestamp '2027-03-31', interval '1 day') as dia
on conflict on constraint coleta_unica do nothing;

insert into operacional.amostra (codigo_barras, coleta_id, contraprova_de, colhida_em)
select a.codigo, c.id, a.contraprova_de, c.instante
from (values (1, 'A-0305', date '2027-03-05', null),
             (2, 'A-0319', date '2027-03-19', null),
             (3, 'A-0322', date '2027-03-22', 'A-0319')) as a (ordem, codigo, dia, contraprova_de)
join operacional.coleta c
  on c.tanque_id = 1 and c.instante = (a.dia + time '06:40') at time zone 'America/Sao_Paulo'
order by a.ordem
on conflict (codigo_barras) do nothing;

-- The dairy plant measures about 0.6% less than the truck.
insert into operacional.descarga_plataforma (rota_id, dia, volume_litros)
select 7, dia::date, 417.50
from generate_series(timestamp '2027-03-01', timestamp '2027-03-31', interval '1 day') as dia
on conflict do nothing;

commit;

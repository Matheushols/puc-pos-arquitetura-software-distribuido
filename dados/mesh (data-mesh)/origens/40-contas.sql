-- Medical bills system. Fictional data: fewer and larger events than in a real operator, to stay light.
\connect contas
\ir comum/planos.sql

create table evento (
    id              bigint generated always as identity,
    guia            text not null,
    beneficiario_id bigint not null,
    plano_id        text not null,
    prestador_id    integer not null,
    tipo_despesa    text not null check (tipo_despesa in ('internacao', 'consulta', 'exame', 'terapia')),
    procedimento    text not null,
    cid             text not null,
    atendido_em     date not null,
    recebido_em     date not null,
    valor_cobrado   numeric(12, 2) not null,
    valor_glosado   numeric(12, 2) not null,
    valor_pago      numeric(12, 2) not null,
    check (valor_pago = valor_cobrado - valor_glosado and recebido_em >= atendido_em)
);

with tipo (tipo_despesa, eventos, fatia, procedimento) as (values
    ('internacao', 100, 0.57, 'Internação clínica'),
    ('consulta',   400, 0.13, 'Consulta eletiva'),
    ('exame',      300, 0.22, 'Exame de imagem'),
    ('terapia',    200, 0.08, 'Sessão de terapia')
),
-- How much each plan spent by month and type, in cents. March of ESSENCIAL-ENF is the example of section 19.
total as (
    select p.plano_id, p.numero, m.*, t.*,
           case when p.plano_id = 'ESSENCIAL-ENF' and m.competencia = '2027-03'
                then (case t.tipo_despesa when 'internacao' then 920000000 when 'consulta' then 215000000
                                          when 'exame' then 348760000 else 130000000 end)::bigint
                else round(100 * vidas_no_mes(p.vidas_sim, m.indice) * p.mensalidade * p.sinistro_sim * t.fatia
                           * (0.96 + m.indice * 7 % 9 * 0.01))::bigint
           end as centavos
    from plano p cross join mes_simulado m cross join tipo t
),
-- The bills arrive late: 93% within 10 days after the month, the last ones almost 90 days later.
evento_simulado as (
    select t.*, i, t.centavos / eventos + case when i <= t.centavos % eventos then 1 else 0 end as pago,
           least(case when i % 100 < 93 then 1 + i % 10 when i % 100 < 97 then 15 + i % 15
                      when i % 100 < 99 then 31 + i % 28 else 61 + i % 27 end,
                 date '2027-04-11' - t.fim) as atraso
    from total t cross join generate_series(1, eventos) i
)
insert into evento (guia, beneficiario_id, plano_id, prestador_id, tipo_despesa, procedimento, cid, atendido_em, recebido_em,
                    valor_cobrado, valor_glosado, valor_pago)
select 'G-' || competencia || '-' || numero || '-' || upper(left(tipo_despesa, 3)) || '-' || i,
       numero * 1000000 + 1 + (i * 37 + indice * 101) % 4800, plano_id, 1 + (i * 17 + numero) % 2000, tipo_despesa, procedimento,
       case -- Seven people with a rare condition in the smallest plan: the group that RN07 hides.
            when plano_id = 'PREMIUM-APT' and tipo_despesa = 'consulta' and indice = 14 and i <= 7 then 'E13'
            when tipo_despesa <> 'consulta' then 'Z00'
            else (array['E11', 'I10', 'J06', 'M54', 'E10', 'I10', 'Z00', 'K21'])[1 + i % 8] end,
       inicio + i % (fim - inicio + 1), fim + atraso,
       (pago + glosa) / 100.0, glosa / 100.0, pago / 100.0
from (select *, case when i % 12 = 0 then pago / 10 else 0 end as glosa from evento_simulado) e;

-- After the load: checking row by row would take most of the startup time.
alter table evento add primary key (id), add foreign key (plano_id) references plano;

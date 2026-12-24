-- The 14 plans, copied to every system that needs them. Fictional data.
create table plano (
    plano_id      text primary key,
    nome          text not null,
    numero        integer not null unique,
    situacao      text not null default 'ATIVO',
    -- Parameters of the simulation, not of the business.
    vidas_sim     integer not null,
    mensalidade   numeric(10, 2) not null,
    sinistro_sim  numeric(4, 3) not null
);

insert into plano (plano_id, nome, numero, vidas_sim, mensalidade, sinistro_sim) values
    ('ESSENCIAL-ENF', 'Essencial Enfermaria', 1, 48000, 410, 0.820),
    ('ESSENCIAL-APT', 'Essencial Apartamento', 2, 36000, 560, 0.790),
    ('CLASSICO-ENF', 'Clássico Enfermaria', 3, 72000, 455, 0.845),
    ('CLASSICO-APT', 'Clássico Apartamento', 4, 54000, 620, 0.810),
    ('EXECUTIVO-APT', 'Executivo Apartamento', 5, 22000, 980, 0.740),
    ('EMPRESARIAL-ENF', 'Empresarial Enfermaria', 6, 96000, 380, 0.875),
    ('EMPRESARIAL-APT', 'Empresarial Apartamento', 7, 64000, 540, 0.835),
    ('REGIONAL-ENF', 'Regional Enfermaria', 8, 70000, 290, 0.860),
    ('REGIONAL-APT', 'Regional Apartamento', 9, 28000, 430, 0.800),
    ('JOVEM-ENF', 'Jovem Enfermaria', 10, 38000, 240, 0.610),
    ('FAMILIA-ENF', 'Família Enfermaria', 11, 34000, 470, 0.830),
    ('FAMILIA-APT', 'Família Apartamento', 12, 20000, 650, 0.815),
    ('SENIOR-ENF', 'Sênior Enfermaria', 13, 12000, 890, 0.965),
    ('PREMIUM-APT', 'Premium Apartamento', 14, 6000, 1650, 0.705);

-- The 15 months of the simulation: 2026-01 (0) to 2027-03 (14).
create view mes_simulado as
select n as indice, inicio, (inicio + interval '1 month - 1 day')::date as fim, to_char(inicio, 'YYYY-MM') as competencia
from (select n, (date '2026-01-01' + make_interval(months => n))::date as inicio from generate_series(0, 14) n) m;

-- 80% of the lives come from before 2026. The others joined evenly over the 15 months, so March 2027 has vidas_sim lives.
create function vidas_no_mes(vidas integer, indice integer) returns integer language sql immutable as $$
    select vidas - vidas / 5 + (vidas / 5) / 15 * (indice + 1) + least((vidas / 5) % 15, indice + 1)
$$;

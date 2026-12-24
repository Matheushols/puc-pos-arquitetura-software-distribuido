-- Registration system: 600 thousand active lives in March 2027. Fictional data.
\connect beneficiarios
\ir comum/planos.sql

create table beneficiario (
    id          bigint not null,
    plano_id    text not null,
    carteirinha text not null,
    entrada     date not null,
    saida       date
);

insert into beneficiario (id, plano_id, carteirinha, entrada)
select numero * 1000000 + i, plano_id, lpad((numero * 1000000 + i)::text, 12, '0'),
       case when i <= vidas_sim - vidas_sim / 5 then date '2015-01-01' + (i * 7 % 4000)
            else (date '2026-01-01' + make_interval(months => (i - (vidas_sim - vidas_sim / 5) - 1) % 15))::date + i % 28
       end
from plano, generate_series(1, vidas_sim) i;

-- People who left before 2026: they must not count in any month.
insert into beneficiario (id, plano_id, carteirinha, entrada, saida)
select numero * 1000000 + 900000 + i, plano_id, lpad((numero * 1000000 + 900000 + i)::text, 12, '0'),
       date '2016-01-01' + i % 1000, date '2025-01-01' + i % 360
from plano, generate_series(1, vidas_sim / 50) i;

-- After the load: checking row by row would take most of the startup time.
alter table beneficiario add primary key (id), add foreign key (plano_id) references plano;

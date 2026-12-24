-- Authorizations system. Fictional data.
\connect autorizacoes

create table pedido (
    id             bigint primary key,
    beneficiario_id bigint not null,
    prestador_id   integer not null,
    procedimento   text not null,
    situacao       text not null check (situacao in ('APROVADO', 'NEGADO', 'EM_ANALISE')),
    pedido_em      date not null,
    respondido_em  date
);

insert into pedido
select i, (1 + i % 14) * 1000000 + 1 + i * 13 % 4800, 1 + i * 7 % 2000,
       (array['Ressonância magnética', 'Cirurgia eletiva', 'Tomografia', 'Fisioterapia', 'Quimioterapia'])[1 + i % 5],
       case when dia > date '2027-04-05' then 'EM_ANALISE' when i % 9 = 0 then 'NEGADO' else 'APROVADO' end,
       dia, case when dia <= date '2027-04-05' then dia + i % 6 end
from (select i, date '2027-01-01' + i % 100 as dia from generate_series(1, 20000) i) p;

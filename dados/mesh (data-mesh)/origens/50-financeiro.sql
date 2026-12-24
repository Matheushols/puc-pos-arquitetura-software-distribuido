-- Billing system: 40 collective contracts per plan. Fictional data.
\connect financeiro
\ir comum/planos.sql

create table fatura (
    id          bigint generated always as identity primary key,
    contrato    text not null,
    plano_id    text not null references plano,
    competencia text not null,
    valor       numeric(14, 2) not null,
    situacao    text not null check (situacao in ('FATURADA', 'CANCELADA')),
    vencimento  date not null,
    pago_em     date
);

-- Some invoices were never paid: they count as revenue (RN04).
insert into fatura (contrato, plano_id, competencia, valor, situacao, vencimento, pago_em)
select 'C-' || numero || '-' || i, plano_id, competencia,
       (centavos / 40 + case when i <= centavos % 40 then 1 else 0 end) / 100.0, 'FATURADA', inicio + 9,
       case when i % 13 <> 0 then inicio + 5 + i % 10 end
from (select p.numero, p.plano_id, m.competencia, m.inicio, (100 * vidas_no_mes(p.vidas_sim, m.indice) * p.mensalidade)::bigint as centavos
      from plano p cross join mes_simulado m) t
cross join generate_series(1, 40) i;

-- Issued by mistake and canceled: they do not count.
insert into fatura (contrato, plano_id, competencia, valor, situacao, vencimento)
select 'C-' || numero || '-1', plano_id, competencia, 12345.67, 'CANCELADA', inicio + 9
from plano cross join mes_simulado where indice % 4 = 2;

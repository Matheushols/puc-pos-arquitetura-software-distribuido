-- Providers system. Fictional data.
\connect rede

create table prestador (
    id                 integer primary key,
    nome               text not null,
    tipo               text not null,
    cidade             text not null,
    uf                 char(2) not null,
    credenciado_em     date not null,
    descredenciado_em  date
);

insert into prestador
select i, tipo || ' fictício ' || i, tipo, cidade, 'MG', date '2010-01-01' + (i * 11 % 5000),
       case when i % 25 = 0 then date '2026-01-01' + i % 300 end
from (select i, (array['Hospital', 'Clínica', 'Laboratório', 'Consultório'])[1 + i % 4] as tipo,
             (array['Belo Horizonte', 'Contagem', 'Betim', 'Uberlândia', 'Juiz de Fora', 'Montes Claros'])[1 + i % 6] as cidade
      from generate_series(1, 2000) i) p;

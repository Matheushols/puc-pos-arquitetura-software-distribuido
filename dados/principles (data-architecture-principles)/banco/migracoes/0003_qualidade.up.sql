-- Each dbt build. "sucesso" stays null while it runs, or if it dies halfway.
create table qualidade.transformacao (
    id           uuid primary key,
    iniciada_em  timestamptz not null default clock_timestamp(),
    terminada_em timestamptz,
    sucesso      boolean
);

create table qualidade.execucao (
    id           bigint generated always as identity primary key,
    mes          char(7)     not null check (mes ~ '^\d{4}-(0[1-9]|1[0-2])$'),
    iniciada_em  timestamptz not null,
    terminada_em timestamptz not null default now()
);
create index execucao_mes on qualidade.execucao (mes, id desc);

create table qualidade.resultado (
    execucao_id bigint       not null references qualidade.execucao,
    regra       varchar(120) not null,
    dimensao    varchar(20)  not null,
    tabela      varchar(80)  not null,
    dono        varchar(60)  not null,
    critica     boolean      not null,
    escopo      varchar(10)  not null check (escopo in ('MES', 'PRODUTOR')),
    situacao    varchar(10)  not null check (situacao in ('APROVADA', 'ALERTA', 'REPROVADA', 'ERRO')),
    valor       numeric,
    primary key (execucao_id, regra)
);


-- Producers that break a critical rule of scope PRODUTOR: only their payments are blocked.
create table qualidade.produtor_reprovado (
    execucao_id bigint       not null,
    regra       varchar(120) not null,
    produtor_id int          not null,
    primary key (execucao_id, regra, produtor_id),
    foreign key (execucao_id, regra) references qualidade.resultado
);

grant select, insert on qualidade.execucao, qualidade.resultado, qualidade.produtor_reprovado to qualidade;
grant select on qualidade.execucao, qualidade.resultado, qualidade.produtor_reprovado to pagamento;

grant usage on schema qualidade to transformacao;
grant select, insert, update (terminada_em, sucesso) on qualidade.transformacao to transformacao;
grant select on qualidade.transformacao to pagamento;

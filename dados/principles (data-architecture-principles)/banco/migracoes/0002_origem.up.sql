create table operacional.produtor (
    id                     int primary key,
    nome                   varchar(120) not null,
    cpf_hash               varchar(64) unique,
    conta_bancaria_cifrada bytea
);

create table operacional.fazenda (
    id          int primary key,
    produtor_id int          not null references operacional.produtor,
    nome        varchar(120) not null,
    municipio   varchar(80)  not null,
    rota_id     int          not null
);
create index fazenda_produtor on operacional.fazenda (produtor_id);

create table operacional.tanque (
    id                int primary key,
    fazenda_id        int not null references operacional.fazenda,
    capacidade_litros int not null check (capacidade_litros > 0)
);
create index tanque_fazenda on operacional.tanque (fazenda_id);

create table operacional.coleta (
    id            uuid primary key,
    tanque_id     int            not null references operacional.tanque,
    instante      timestamptz    not null,
    volume_litros numeric(10, 2) not null check (volume_litros > 0),
    temperatura_c numeric(4, 1)  not null,
    caminhao      varchar(20),
    recebida_em   timestamptz    not null default now(),
    constraint coleta_unica unique (tanque_id, instante)
);

create table operacional.amostra (
    codigo_barras  varchar(20) primary key,
    coleta_id      uuid        not null constraint amostra_por_coleta unique references operacional.coleta,
    contraprova_de varchar(20) constraint contraprova_unica unique references operacional.amostra,
    colhida_em     timestamptz not null,
    check (contraprova_de <> codigo_barras)
);

create table operacional.analise (
    codigo_barras  varchar(20) primary key references operacional.amostra,
    analisada_em   date          not null,
    gordura_pct    numeric(5, 2) not null,
    proteina_pct   numeric(5, 2) not null,
    ccs_mil        int           not null check (ccs_mil > 0),
    cbt_mil        int           not null check (cbt_mil > 0),
    arquivo_origem varchar(200)  not null,
    importada_em   timestamptz   not null default now()
);

-- Volume measured at the dairy plant. It feeds the transport loss indicator, never the payment (RN07).
create table operacional.descarga_plataforma (
    rota_id       int            not null,
    dia           date           not null,
    volume_litros numeric(12, 2) not null check (volume_litros >= 0),
    primary key (rota_id, dia)
);

-- Source data is immutable (ADR-D01-03): no role gets update or delete.
grant select (id, nome) on operacional.produtor to transformacao, qualidade, pagamento;
grant select on operacional.fazenda, operacional.tanque
    to coleta, transformacao, qualidade, pagamento;
grant select, insert on operacional.coleta, operacional.amostra to coleta;
grant select, insert on operacional.descarga_plataforma to coleta;
grant select on operacional.amostra to laboratorio;
grant select, insert on operacional.analise to laboratorio;
grant select on operacional.coleta, operacional.amostra, operacional.analise, operacional.descarga_plataforma
    to transformacao, qualidade;
grant select on operacional.amostra, operacional.analise to pagamento;

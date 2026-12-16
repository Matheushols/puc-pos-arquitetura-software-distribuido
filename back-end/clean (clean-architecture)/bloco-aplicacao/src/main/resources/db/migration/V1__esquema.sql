-- Section 7.5: the tables belong to the outer circle. The use cases never see them.

create table condominio (
    id                varchar(40)   primary key,
    nome              varchar(120)  not null,
    cidade            varchar(80)   not null,
    fundo_reserva_pct numeric(5, 2) not null check (fundo_reserva_pct >= 0),
    dia_vencimento    smallint      not null check (dia_vencimento between 1 and 28),
    -- Civil Code, art. 1.336, § 1º: the penalty is at most 2%.
    multa_pct         numeric(5, 2) not null check (multa_pct between 0 and 2),
    juros_mes_pct     numeric(5, 2) not null check (juros_mes_pct >= 0)
);

create table unidade (
    id            uuid        primary key,
    condominio_id varchar(40) not null references condominio (id),
    identificacao varchar(20) not null,
    fracao_num    bigint      not null,
    fracao_den    bigint      not null,
    unique (condominio_id, identificacao),
    check (fracao_num > 0 and fracao_num <= fracao_den)
);

create table condomino (
    id         uuid         primary key,
    unidade_id uuid         not null references unidade (id),
    nome       varchar(120) not null,
    email      varchar(160) not null,
    papel      varchar(20)  not null check (papel in ('PROPRIETARIO', 'INQUILINO'))
);
create index condomino_unidade on condomino (unidade_id);

create table despesa (
    id            uuid           primary key,
    condominio_id varchar(40)    not null references condominio (id),
    competencia   char(7)        not null,
    categoria     varchar(20)    not null,
    descricao     varchar(200)   not null,
    valor         numeric(12, 2) not null check (valor > 0)
);
create index despesa_competencia on despesa (condominio_id, competencia);

-- RN05: a month is closed once, so the key is the month itself.
create table rateio (
    condominio_id       varchar(40)    not null references condominio (id),
    competencia         char(7)        not null,
    despesas_ordinarias numeric(12, 2) not null,
    fundo_reserva       numeric(12, 2) not null,
    sobra_fundo         numeric(12, 2) not null check (sobra_fundo >= 0),
    fechado_em          timestamptz    not null,
    cobrado_em          timestamptz,
    primary key (condominio_id, competencia)
);

create table cota (
    condominio_id varchar(40)    not null,
    competencia   char(7)        not null,
    unidade_id    uuid           not null references unidade (id),
    valor         numeric(12, 2) not null check (valor >= 0),
    primary key (condominio_id, competencia, unidade_id),
    foreign key (condominio_id, competencia) references rateio (condominio_id, competencia)
);

create table cobranca (
    id              uuid           primary key,
    unidade_id      uuid           not null references unidade (id),
    competencia     char(7)        not null,
    principal       numeric(12, 2) not null,
    vencimento      date           not null,
    nosso_numero    varchar(30)    not null unique,
    linha_digitavel varchar(80)    not null,
    pago_em         date,
    valor_pago      numeric(12, 2),
    dias_atraso     integer        not null default 0,
    multa           numeric(12, 2) not null default 0,
    juros           numeric(12, 2) not null default 0,
    status          varchar(20)    not null check (status in ('EMITIDA', 'PAGA', 'PAGA_COM_ENCARGOS')),
    unique (unidade_id, competencia)
);
create index cobranca_em_aberto on cobranca (status) where status = 'EMITIDA';

create table reserva (
    id            uuid        primary key,
    condominio_id varchar(40) not null references condominio (id),
    unidade_id    uuid        not null references unidade (id),
    area          varchar(20) not null check (area in ('SALAO_FESTAS', 'CHURRASQUEIRA')),
    dia           date        not null,
    status        varchar(25) not null
        check (status in ('CONFIRMADA', 'CANCELADA_SEM_CUSTO', 'CANCELADA_COM_TAXA')),
    criada_em     timestamptz not null,
    cancelada_em  timestamptz
);
-- RN11 even with simultaneous requests: one confirmed booking per area and day.
create unique index reserva_uma_por_area_e_dia on reserva (condominio_id, area, dia) where status = 'CONFIRMADA';
create index reserva_unidade on reserva (unidade_id, area, dia);

-- RN13: an item waits for the next charge of its unit (cobranca_id empty) and is then attached to it.
create table item_adicional (
    id          uuid           primary key,
    unidade_id  uuid           not null references unidade (id),
    cobranca_id uuid           references cobranca (id),
    reserva_id  uuid           references reserva (id),
    descricao   varchar(200)   not null,
    valor       numeric(12, 2) not null
);
create index item_adicional_pendente on item_adicional (unidade_id) where cobranca_id is null;
create index item_adicional_cobranca on item_adicional (cobranca_id);

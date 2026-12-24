create table operacional.tabela_preco (
    versao        varchar(20) primary key,
    vigente_desde date        not null unique,
    regras        jsonb       not null,
    aprovada_por  varchar(80) not null
);

create table operacional.fechamento (
    id                      bigint generated always as identity primary key,
    mes                     char(7)     not null,
    executado_em            timestamptz not null,
    executado_por           varchar(60) not null,
    linhagem_registrada_em  timestamptz
);

create table operacional.envio_erp (
    id        bigint generated always as identity primary key,
    mes       char(7)     not null,
    criado_em timestamptz not null,
    criado_por varchar(60) not null
);

create table operacional.pagamento (
    produtor_id    int            not null references operacional.produtor,
    mes            char(7)        not null check (mes ~ '^\d{4}-(0[1-9]|1[0-2])$'),
    versao_calculo int            not null check (versao_calculo > 0),
    origem         varchar(10)    not null check (origem in ('ORDENHA', 'PLANILHA')),
    litros         numeric(12, 2) not null,
    preco_litro    numeric(8, 2),
    valor_bruto    numeric(14, 2),
    -- What goes to the ERP: the gross value, or only the difference when the version corrects one already sent.
    valor_a_pagar  numeric(14, 2),
    tabela_versao  varchar(20)    not null references operacional.tabela_preco,
    status         varchar(12)    not null
        check (status in ('CALCULADO', 'BLOQUEADO', 'APROVADO', 'ENVIADO', 'CONTESTADO', 'RECALCULADO')),
    motivo_bloqueio text,
    calculado_em   timestamptz    not null,
    envio_id       bigint references operacional.envio_erp,
    primary key (produtor_id, mes, versao_calculo),
    check (status = 'BLOQUEADO' or (preco_litro is not null and valor_bruto is not null and valor_a_pagar is not null)),
    check ((status = 'BLOQUEADO') = (motivo_bloqueio is not null))
);
create index pagamento_mes_status on operacional.pagamento (mes, status);

create table operacional.pagamento_componente (
    produtor_id     int           not null,
    mes             char(7)       not null,
    versao_calculo  int           not null,
    componente      varchar(10)   not null check (componente in ('BASE', 'GORDURA', 'PROTEINA', 'CCS', 'CBT')),
    valor_medido    numeric(14, 4),
    faixa           varchar(60)   not null,
    valor_por_litro numeric(8, 2) not null,
    primary key (produtor_id, mes, versao_calculo, componente),
    foreign key (produtor_id, mes, versao_calculo) references operacional.pagamento
);

create table operacional.pagamento_analise (
    produtor_id    int         not null,
    mes            char(7)     not null,
    versao_calculo int         not null,
    codigo_barras  varchar(20) not null references operacional.analise,
    primary key (produtor_id, mes, versao_calculo, codigo_barras),
    foreign key (produtor_id, mes, versao_calculo) references operacional.pagamento
);

create table operacional.contestacao (
    id                       uuid primary key,
    produtor_id              int         not null,
    mes                      char(7)     not null,
    versao_contestada        int         not null,
    motivo                   text        not null,
    status                   varchar(12) not null check (status in ('ABERTA', 'EM_ANALISE', 'RESPONDIDA')),
    resultado                varchar(12) check (resultado in ('PROCEDENTE', 'IMPROCEDENTE')),
    resposta                 text,
    versao_calculo_resultante int,
    aberta_em                timestamptz not null,
    responder_ate            date        not null,
    respondida_em            timestamptz,
    foreign key (produtor_id, mes, versao_contestada) references operacional.pagamento,
    foreign key (produtor_id, mes, versao_calculo_resultante) references operacional.pagamento,
    check ((status = 'RESPONDIDA') = (resultado is not null and respondida_em is not null))
);
create unique index contestacao_em_aberto on operacional.contestacao (produtor_id, mes) where status <> 'RESPONDIDA';

create table operacional.acesso (
    login       varchar(60) primary key,
    senha_hash  varchar(72) not null,
    papel       varchar(12) not null check (papel in ('FINANCEIRO', 'CURADOR', 'PRODUTOR')),
    produtor_id int references operacional.produtor,
    check ((papel = 'PRODUTOR') = (produtor_id is not null))
);

-- Holds no rows. Locking it makes closings, approvals, shipments and contestations run one at a time.
create table operacional.trava_pagamento (unica boolean primary key);
grant select, update on operacional.trava_pagamento to pagamento;

-- A calculation is never rewritten: only the status, and what follows from it, can change.
grant select on operacional.tabela_preco to pagamento, transformacao, qualidade;
grant select, insert, update (linhagem_registrada_em) on operacional.fechamento to pagamento;
grant select, insert on operacional.envio_erp to pagamento;
grant select, insert, update (status, envio_id) on operacional.pagamento to pagamento;
grant select, insert on operacional.pagamento_componente, operacional.pagamento_analise to pagamento;
grant select, insert, update (status, resultado, resposta, versao_calculo_resultante, respondida_em)
    on operacional.contestacao to pagamento;
grant select, insert on operacional.acesso to pagamento;

-- Section 10.3: persisted entities of the Hospeda API.

CREATE TABLE hotel (
    id                       varchar(60)  PRIMARY KEY,
    nome                     varchar(120) NOT NULL,
    cidade                   varchar(80)  NOT NULL,
    uf                       char(2)      NOT NULL,
    fuso                     varchar(40)  NOT NULL,
    taxa_servico_pct         numeric(5, 2) NOT NULL CHECK (taxa_servico_pct >= 0),
    dias_cancelamento_gratis smallint     NOT NULL CHECK (dias_cancelamento_gratis >= 0)
);

CREATE TABLE tipo_quarto (
    hotel_id           varchar(60)  NOT NULL REFERENCES hotel (id),
    codigo             varchar(10)  NOT NULL,
    nome               varchar(80)  NOT NULL,
    capacidade_adultos smallint     NOT NULL CHECK (capacidade_adultos > 0),
    quantidade         smallint     NOT NULL CHECK (quantidade >= 0),
    PRIMARY KEY (hotel_id, codigo)
);

-- RN01 and RN02: the CHECK keeps even a bug from selling more units than exist.
CREATE TABLE inventario (
    hotel_id        varchar(60) NOT NULL,
    tipo            varchar(10) NOT NULL,
    noite           date        NOT NULL,
    total           smallint    NOT NULL,
    vendidos        smallint    NOT NULL DEFAULT 0,
    vendas_fechadas boolean     NOT NULL DEFAULT false,
    PRIMARY KEY (hotel_id, tipo, noite),
    FOREIGN KEY (hotel_id, tipo) REFERENCES tipo_quarto (hotel_id, codigo),
    CONSTRAINT inventario_sem_overbooking CHECK (vendidos >= 0 AND vendidos <= total)
);

CREATE TABLE tarifa (
    hotel_id varchar(60)    NOT NULL,
    tipo     varchar(10)    NOT NULL,
    noite    date           NOT NULL,
    valor    numeric(10, 2) NOT NULL CHECK (valor > 0),
    PRIMARY KEY (hotel_id, tipo, noite),
    FOREIGN KEY (hotel_id, tipo) REFERENCES tipo_quarto (hotel_id, codigo)
);

CREATE TABLE regra_minimo_noites (
    id       bigserial   PRIMARY KEY,
    hotel_id varchar(60) NOT NULL REFERENCES hotel (id),
    inicio   date        NOT NULL,
    fim      date        NOT NULL,
    minimo   smallint    NOT NULL CHECK (minimo > 1),
    CHECK (fim >= inicio)
);

-- The consumers registered in the gateway: the id is the X-Consumer-Username it sends.
CREATE TABLE parceiro (
    id       varchar(60)  PRIMARY KEY,
    nome     varchar(120) NOT NULL,
    tipo     varchar(10)  NOT NULL CHECK (tipo IN ('PARCEIRO', 'HOTEL', 'OPERACAO')),
    plano    varchar(20)  NOT NULL,
    email    varchar(120) NOT NULL,
    hotel_id varchar(60)  REFERENCES hotel (id),
    CHECK ((tipo = 'HOTEL') = (hotel_id IS NOT NULL))
);

CREATE TABLE reserva (
    codigo                   char(10)       PRIMARY KEY,
    parceiro_id              varchar(60)    NOT NULL REFERENCES parceiro (id),
    hotel_id                 varchar(60)    NOT NULL,
    tipo                     varchar(10)    NOT NULL,
    chegada                  date           NOT NULL,
    saida                    date           NOT NULL,
    adultos                  smallint       NOT NULL CHECK (adultos > 0),
    hospede_nome_cifrado     text,
    hospede_email_cifrado    text,
    hospede_telefone_cifrado text,
    observacoes_cifrado      text,
    chegada_prevista         time,
    subtotal                 numeric(10, 2) NOT NULL,
    taxa_servico             numeric(10, 2) NOT NULL,
    total                    numeric(10, 2) NOT NULL,
    status                   varchar(12)    NOT NULL,
    multa_no_show            numeric(10, 2),
    versao                   bigint         NOT NULL,
    criada_em                timestamptz    NOT NULL,
    dados_apagados_em        timestamptz,
    FOREIGN KEY (hotel_id, tipo) REFERENCES tipo_quarto (hotel_id, codigo),
    CHECK (saida > chegada)
);

CREATE INDEX reserva_por_parceiro ON reserva (parceiro_id, codigo);
CREATE INDEX reserva_por_hotel ON reserva (hotel_id, codigo);

CREATE TABLE diaria_reservada (
    reserva_codigo char(10)       NOT NULL REFERENCES reserva (codigo),
    noite          date           NOT NULL,
    tarifa         numeric(10, 2) NOT NULL,
    PRIMARY KEY (reserva_codigo, noite)
);

CREATE TABLE cancelamento (
    reserva_codigo char(10)       PRIMARY KEY REFERENCES reserva (codigo),
    em             timestamptz    NOT NULL,
    multa          numeric(10, 2) NOT NULL,
    motivo         varchar(200),
    solicitante    varchar(60)    NOT NULL
);

-- Section 9.4: the key is per partner, so two partners may use the same UUID.
CREATE TABLE chave_idempotencia (
    parceiro_id         varchar(60) NOT NULL REFERENCES parceiro (id),
    chave               uuid        NOT NULL,
    hash_requisicao     char(64)    NOT NULL,
    estado              varchar(20) NOT NULL CHECK (estado IN ('EM_PROCESSAMENTO', 'CONCLUIDA')),
    status_resposta     smallint,
    cabecalhos_resposta jsonb,
    corpo_resposta      text,
    iniciada_em         timestamptz NOT NULL,
    expira_em           timestamptz NOT NULL,
    PRIMARY KEY (parceiro_id, chave)
);

CREATE INDEX chave_idempotencia_expira ON chave_idempotencia (expira_em);

CREATE TABLE assinatura_webhook (
    id              uuid         PRIMARY KEY,
    parceiro_id     varchar(60)  NOT NULL REFERENCES parceiro (id),
    url             varchar(500) NOT NULL,
    eventos         varchar(200) NOT NULL,
    segredo_cifrado text         NOT NULL,
    falhas_seguidas integer      NOT NULL DEFAULT 0,
    suspensa_ate    timestamptz,
    criada_em       timestamptz  NOT NULL
);

CREATE INDEX assinatura_por_parceiro ON assinatura_webhook (parceiro_id);

-- The outbox (section 10.3): written in the same transaction as the booking, sent later by the dispatcher.
CREATE TABLE entrega_webhook (
    id                 uuid         PRIMARY KEY,
    assinatura_id      uuid         NOT NULL REFERENCES assinatura_webhook (id) ON DELETE CASCADE,
    evento             varchar(40)  NOT NULL,
    corpo              text         NOT NULL,
    tentativas         smallint     NOT NULL DEFAULT 0,
    proxima_tentativa  timestamptz  NOT NULL,
    status             varchar(30)  NOT NULL,
    ultimo_status_http smallint,
    criada_em          timestamptz  NOT NULL,
    entregue_em        timestamptz
);

CREATE INDEX entrega_a_enviar ON entrega_webhook (proxima_tentativa)
    WHERE status IN ('PENDENTE', 'AGUARDANDO_NOVA_TENTATIVA');

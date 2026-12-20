CREATE TABLE loja (
    id         integer PRIMARY KEY,
    nome       varchar(80)   NOT NULL,
    cidade_uf  varchar(60)   NOT NULL,
    latitude   numeric(9, 6) NOT NULL,
    longitude  numeric(9, 6) NOT NULL,
    abertura   time          NOT NULL,
    fechamento time          NOT NULL
);

-- A sample of the 86 stores, all fictitious. The ids are the ones of the monolith.
INSERT INTO loja VALUES
    (12, 'Balcão Aldeota',   'Fortaleza/CE',   -3.739074, -38.491349, '07:00', '22:00'),
    (13, 'Balcão Varjota',   'Fortaleza/CE',   -3.727757, -38.485610, '07:00', '22:00'),
    (14, 'Balcão Meireles',  'Fortaleza/CE',   -3.717910, -38.485779, '07:00', '23:00'),
    (15, 'Balcão Papicu',    'Fortaleza/CE',   -3.740257, -38.466985, '07:00', '22:00'),
    (16, 'Balcão Messejana', 'Fortaleza/CE',   -3.843479, -38.483220, '07:30', '21:30'),
    (40, 'Balcão Tirol',     'Natal/RN',       -5.800100, -35.198900, '07:00', '22:00'),
    (60, 'Balcão Tambaú',    'João Pessoa/PB', -7.115500, -34.824700, '07:00', '22:00');

CREATE TABLE separacao (
    pedido_id         uuid PRIMARY KEY,
    loja_id           integer      NOT NULL REFERENCES loja,
    codigo_retirada   varchar(6)   NOT NULL,
    cliente_nome      varchar(80)  NOT NULL,
    autorizado        varchar(80),                        -- RN10: who else may pick up
    desconto_pendente boolean      NOT NULL,
    pago_na_retirada  boolean      NOT NULL,
    status            varchar(20)  NOT NULL,
    prioritaria       boolean      NOT NULL DEFAULT false,
    recebida_em       timestamptz,
    prazo             timestamptz,
    pronta_em         timestamptz,
    retirada_em       timestamptz,
    farmaceutico_crf  varchar(12),
    receita_retida    boolean      NOT NULL DEFAULT false,
    traceparent       varchar(64)                         -- trace of the order, resumed at the counter
);
CREATE INDEX separacao_fila ON separacao (loja_id, status, prioritaria DESC, prazo);
CREATE INDEX separacao_pronta ON separacao (pronta_em) WHERE status = 'PRONTA';

CREATE TABLE item_separacao (
    pedido_id  uuid         NOT NULL REFERENCES separacao,
    sku        varchar(14)  NOT NULL,
    nome       varchar(120) NOT NULL,
    quantidade integer      NOT NULL,
    classe     varchar(20)  NOT NULL,
    situacao   varchar(12)  NOT NULL DEFAULT 'NO_PEDIDO'
               CHECK (situacao IN ('NO_PEDIDO', 'SEM_PRODUTO', 'SEM_RECEITA')),
    PRIMARY KEY (pedido_id, sku)
);

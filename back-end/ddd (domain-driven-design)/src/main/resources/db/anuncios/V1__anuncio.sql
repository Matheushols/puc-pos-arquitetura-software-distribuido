CREATE TABLE anuncio
(
    id              UUID PRIMARY KEY,
    proprietario_id UUID          NOT NULL,
    logradouro      VARCHAR(200)  NOT NULL,
    bairro          VARCHAR(100)  NOT NULL,
    cidade          VARCHAR(100)  NOT NULL,
    quartos         SMALLINT      NOT NULL CHECK (quartos >= 0),
    area_m2         NUMERIC(8, 2) NOT NULL CHECK (area_m2 > 0),
    valor_pedido    NUMERIC(12, 2) NOT NULL CHECK (valor_pedido > 0),
    status          VARCHAR(20)   NOT NULL CHECK (status IN ('DISPONIVEL', 'ALUGADO', 'DESOCUPADO', 'RETIRADO')),
    -- Only the identifier of the lease: no foreign key crosses schemas (section 11.5).
    contrato_id     UUID,
    versao          BIGINT        NOT NULL
);

-- RN-A01: one active ad per home, even with two requests at the same time.
CREATE UNIQUE INDEX anuncio_ativo_por_imovel
    ON anuncio (lower(logradouro), lower(bairro), lower(cidade))
    WHERE status <> 'RETIRADO';

CREATE INDEX anuncio_busca ON anuncio (lower(cidade), quartos) WHERE status = 'DISPONIVEL';

GRANT USAGE ON SCHEMA anuncios TO ${usuarioAplicacao};
GRANT SELECT, INSERT, UPDATE ON anuncio TO ${usuarioAplicacao};

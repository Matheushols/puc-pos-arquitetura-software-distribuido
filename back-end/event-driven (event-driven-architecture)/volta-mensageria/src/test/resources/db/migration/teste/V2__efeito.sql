-- The visible effect of the test consumer: one row per applied event.
CREATE TABLE efeito (
    evento_id UUID PRIMARY KEY,
    compra_id UUID        NOT NULL,
    pedido    VARCHAR(40) NOT NULL
);

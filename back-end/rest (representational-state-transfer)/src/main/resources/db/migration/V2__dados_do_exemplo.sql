-- Section 17.1: Pousada Serra de São José, in Tiradentes (MG), and the partners of the example.
-- The pousada already sold, through its own website (outside the API), one of its two suites and two of its four
-- Superior rooms for the Corpus Christi long weekend.

INSERT INTO hotel (id, nome, cidade, uf, fuso, taxa_servico_pct, dias_cancelamento_gratis) VALUES
    ('pousada-serra-sao-jose', 'Pousada Serra de São José', 'Tiradentes', 'MG', 'America/Sao_Paulo', 10.00, 7),
    ('pousada-largo-do-rosario', 'Pousada Largo do Rosário', 'Ouro Preto', 'MG', 'America/Sao_Paulo', 10.00, 3);

INSERT INTO tipo_quarto (hotel_id, codigo, nome, capacidade_adultos, quantidade) VALUES
    ('pousada-serra-sao-jose', 'STD', 'Standard', 2, 6),
    ('pousada-serra-sao-jose', 'SUP', 'Superior', 3, 4),
    ('pousada-serra-sao-jose', 'SUI', 'Suíte com hidromassagem', 2, 2),
    ('pousada-largo-do-rosario', 'STD', 'Standard', 2, 8);

-- May and June 2027, one row per room type and night.
INSERT INTO inventario (hotel_id, tipo, noite, total)
SELECT t.hotel_id, t.codigo, noite::date, t.quantidade
  FROM tipo_quarto t
 CROSS JOIN generate_series(date '2027-05-01', date '2027-06-30', interval '1 day') AS noite;

-- Regular rate, and the holiday rate on the nights of 27, 28 and 29 May.
INSERT INTO tarifa (hotel_id, tipo, noite, valor)
SELECT i.hotel_id, i.tipo, i.noite,
       CASE WHEN i.noite BETWEEN date '2027-05-27' AND date '2027-05-29' THEN r.feriado ELSE r.regular END
  FROM inventario i
  JOIN (VALUES ('pousada-serra-sao-jose', 'STD', 320.00, 420.00),
               ('pousada-serra-sao-jose', 'SUP', 420.00, 560.00),
               ('pousada-serra-sao-jose', 'SUI', 600.00, 780.00),
               ('pousada-largo-do-rosario', 'STD', 300.00, 380.00)) AS r (hotel_id, tipo, regular, feriado)
    ON r.hotel_id = i.hotel_id AND r.tipo = i.tipo;

INSERT INTO regra_minimo_noites (hotel_id, inicio, fim, minimo) VALUES
    ('pousada-serra-sao-jose', date '2027-05-27', date '2027-05-29', 3);

UPDATE inventario SET vendidos = 1
 WHERE hotel_id = 'pousada-serra-sao-jose' AND tipo = 'SUI' AND noite BETWEEN date '2027-05-27' AND date '2027-05-29';
UPDATE inventario SET vendidos = 2
 WHERE hotel_id = 'pousada-serra-sao-jose' AND tipo = 'SUP' AND noite BETWEEN date '2027-05-27' AND date '2027-05-29';

-- The gateway consumers (docker/apisix/apisix.yaml) with the same names.
INSERT INTO parceiro (id, nome, tipo, plano, email, hotel_id) VALUES
    ('viaje-minas', 'Viaje Minas', 'PARCEIRO', 'BASICO', 'integracao@viajeminas.exemplo', NULL),
    ('reserva-ja', 'Reserva Já', 'PARCEIRO', 'BASICO', 'dev@reservaja.exemplo', NULL),
    ('rota-turismo', 'Rota Turismo', 'PARCEIRO', 'PROFISSIONAL', 'ti@rotaturismo.exemplo', NULL),
    ('pousada-serra', 'Pousada Serra de São José', 'HOTEL', 'HOTEL', 'reservas@pousadaserra.exemplo',
     'pousada-serra-sao-jose'),
    ('operacao', 'Operação da Hospeda', 'OPERACAO', 'INTERNO', 'operacao@hospeda.exemplo', NULL);

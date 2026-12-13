-- Section 16: Barbearia Esquina, its services, the three barbers and the Saturday 2026-12-19 agenda at 08:00.
-- December also gets the finished bookings behind the commission report of section 16.6, Caio's three
-- no-shows (RN09) and Marcos's retained deposit on 2026-12-22. Times are written in the salon's zone (-03).
-- Panel users start without a password: the application sets it from PAINEL_SENHA on startup.

INSERT INTO salao (id, slug, nome, fuso, antecedencia_minima_min, janela_dias)
VALUES (1, 'esquina', 'Barbearia Esquina', 'America/Sao_Paulo', 60, 30);

INSERT INTO servico (id, salao_id, nome, duracao_min, preco) VALUES
    (1, 1, 'Corte',         30, 50.00),
    (2, 1, 'Barba',         20, 35.00),
    (3, 1, 'Corte + barba', 50, 75.00),
    (4, 1, 'Pigmentação',   40, 60.00);

INSERT INTO profissional (id, salao_id, nome, percentual_comissao) VALUES
    (1, 1, 'Rafael', 50.00),
    (2, 1, 'Thiago', 45.00),
    (3, 1, 'Marcos', 40.00);

INSERT INTO profissional_servico (profissional_id, servico_id)
SELECT p.id, s.id FROM profissional p CROSS JOIN servico s;

-- Tuesday (2) to Saturday (6); Sunday and Monday are days off.
INSERT INTO jornada (profissional_id, dia_semana, inicio, fim, pausa_inicio, pausa_fim)
SELECT j.profissional_id, d.dia, j.inicio, j.fim, j.pausa_inicio, j.pausa_fim
FROM (VALUES
        (1, TIME '09:00', TIME '17:00', TIME '12:00', TIME '13:00'),
        (2, TIME '09:00', TIME '14:00', NULL,         NULL),
        (3, TIME '10:00', TIME '18:00', TIME '13:00', TIME '14:00')
     ) AS j (profissional_id, inicio, fim, pausa_inicio, pausa_fim)
CROSS JOIN generate_series(2, 6) AS d (dia);

INSERT INTO cliente (id, salao_id, nome, email, telefone) VALUES
    (1,  1, 'Lucas Andrade',     'lucas@exemplo.com',    '31991000001'),
    (2,  1, 'Gabriel Souza',     'gabriel@exemplo.com',  '31991000002'),
    (3,  1, 'Pedro Lima',        'pedro@exemplo.com',    '31991000003'),
    (4,  1, 'Mateus Rocha',      'mateus@exemplo.com',   '31991000004'),
    (5,  1, 'Gustavo Melo',      'gustavo@exemplo.com',  '31991000005'),
    (6,  1, 'Bruno Teixeira',    'bruno@exemplo.com',    '31991000006'),
    (7,  1, 'Diego Martins',     'diego@exemplo.com',    '31991000007'),
    (8,  1, 'André Carvalho',    'andre@exemplo.com',    '31991000008'),
    (9,  1, 'Rodrigo Pires',     'rodrigo@exemplo.com',  '31991000009'),
    (10, 1, 'Leandro Costa',     'leandro@exemplo.com',  '31991000010'),
    (11, 1, 'Vinícius Ramos',    'vinicius@exemplo.com', '31991000011'),
    (12, 1, 'Eduardo Freitas',   'eduardo@exemplo.com',  '31991000012'),
    (13, 1, 'Henrique Barros',   'henrique@exemplo.com', '31991000013'),
    (14, 1, 'Paulo Moreira',     'paulo@exemplo.com',    '31991000014'),
    (15, 1, 'Renato Dias',       'renato@exemplo.com',   '31991000015'),
    (16, 1, 'Sérgio Nunes',      'sergio@exemplo.com',   '31991000016'),
    (17, 1, 'Fábio Cardoso',     'fabio@exemplo.com',    '31991000017'),
    (18, 1, 'Otávio Mendes',     'otavio@exemplo.com',   '31991000018'),
    (19, 1, 'Igor Fernandes',    'igor@exemplo.com',     '31991000019'),
    (20, 1, 'Wagner Lopes',      'wagner@exemplo.com',   '31991000020'),
    (21, 1, 'Caio Ribeiro',      'caio@exemplo.com',     '31991000021');

-- Section 16.1: the Saturday agenda already booked at 08:00.
INSERT INTO agendamento (profissional_id, servico_id, cliente_id, inicio, fim, preco, sinal, status,
                         token_cancelamento, criado_em)
SELECT a.profissional_id, s.id, a.cliente_id, a.inicio, a.inicio + make_interval(mins => s.duracao_min), s.preco, 0,
       'CONFIRMADO', md5(random()::text), TIMESTAMPTZ '2026-12-10 10:00-03'
FROM (VALUES
        (1, 3, 1,  TIMESTAMPTZ '2026-12-19 09:00-03'),
        (1, 1, 2,  TIMESTAMPTZ '2026-12-19 10:00-03'),
        (1, 1, 3,  TIMESTAMPTZ '2026-12-19 10:30-03'),
        (1, 4, 4,  TIMESTAMPTZ '2026-12-19 11:20-03'),
        (1, 3, 5,  TIMESTAMPTZ '2026-12-19 13:00-03'),
        (1, 1, 6,  TIMESTAMPTZ '2026-12-19 14:30-03'),
        (1, 2, 7,  TIMESTAMPTZ '2026-12-19 15:00-03'),
        (1, 3, 8,  TIMESTAMPTZ '2026-12-19 16:00-03'),
        (2, 1, 9,  TIMESTAMPTZ '2026-12-19 09:00-03'),
        (2, 3, 10, TIMESTAMPTZ '2026-12-19 09:30-03'),
        (2, 1, 11, TIMESTAMPTZ '2026-12-19 10:20-03'),
        (2, 3, 12, TIMESTAMPTZ '2026-12-19 11:00-03'),
        (2, 1, 13, TIMESTAMPTZ '2026-12-19 12:30-03'),
        (3, 3, 14, TIMESTAMPTZ '2026-12-19 10:00-03'),
        (3, 1, 15, TIMESTAMPTZ '2026-12-19 11:00-03'),
        (3, 4, 16, TIMESTAMPTZ '2026-12-19 11:30-03'),
        (3, 1, 17, TIMESTAMPTZ '2026-12-19 14:00-03'),
        (3, 3, 18, TIMESTAMPTZ '2026-12-19 15:10-03'),
        (3, 1, 19, TIMESTAMPTZ '2026-12-19 16:00-03'),
        (3, 1, 20, TIMESTAMPTZ '2026-12-19 17:00-03')
     ) AS a (profissional_id, servico_id, cliente_id, inicio)
JOIN servico s ON s.id = a.servico_id;

-- Section 16.6: the finished bookings of December, spread over the working days 1 to 18, one per hour.
WITH quantidades (profissional_id, servico_id, quantidade) AS (
    VALUES (1, 1, 60), (1, 2, 25), (1, 3, 40), (1, 4, 8),
           (2, 1, 45), (2, 2, 30), (2, 3, 20), (2, 4, 5),
           (3, 1, 70), (3, 2, 10), (3, 3, 35), (3, 4, 12)
), linhas AS (
    SELECT q.profissional_id, q.servico_id,
           row_number() OVER (PARTITION BY q.profissional_id ORDER BY q.servico_id, n) - 1 AS k
    FROM quantidades q CROSS JOIN LATERAL generate_series(1, q.quantidade) AS n
), horarios AS (
    SELECT l.*,
           (DATE '2026-11-30' + (ARRAY[1, 2, 3, 4, 5, 8, 9, 10, 11, 12, 15, 16, 17, 18])[l.k / 10 + 1])::timestamp
               + TIME '08:00' + (l.k % 10) * INTERVAL '1 hour' AS inicio_local
    FROM linhas l
)
INSERT INTO agendamento (profissional_id, servico_id, cliente_id, inicio, fim, preco, sinal, status,
                         token_cancelamento, criado_em)
SELECT h.profissional_id, s.id, 1 + (h.k % 20),
       h.inicio_local AT TIME ZONE 'America/Sao_Paulo',
       (h.inicio_local + make_interval(mins => s.duracao_min)) AT TIME ZONE 'America/Sao_Paulo',
       s.preco, 0, 'CONCLUIDO', md5(random()::text), TIMESTAMPTZ '2026-11-25 10:00-03'
FROM horarios h
JOIN servico s ON s.id = h.servico_id;

-- RN09: Caio missed three times since October, so his next booking needs a deposit.
INSERT INTO agendamento (profissional_id, servico_id, cliente_id, inicio, fim, preco, sinal, status,
                         token_cancelamento, criado_em)
SELECT 2, 1, 21, d.inicio, d.inicio + INTERVAL '30 minutes', 50.00, 0, 'FALTA', md5(random()::text),
       d.inicio - INTERVAL '3 days'
FROM (VALUES (TIMESTAMPTZ '2026-10-10 10:00-03'),
             (TIMESTAMPTZ '2026-11-14 10:00-03'),
             (TIMESTAMPTZ '2026-12-15 10:00-03')) AS d (inicio);

-- Section 16.6: a client paid a R$ 22,50 deposit with Marcos and missed on 2026-12-22. The deposit is retained.
WITH falta AS (
    INSERT INTO agendamento (profissional_id, servico_id, cliente_id, inicio, fim, preco, sinal, status,
                             token_cancelamento, criado_em)
    VALUES (3, 3, 6, TIMESTAMPTZ '2026-12-22 10:00-03', TIMESTAMPTZ '2026-12-22 10:50-03', 75.00, 22.50, 'FALTA',
            md5(random()::text), TIMESTAMPTZ '2026-12-15 18:00-03')
    RETURNING id
)
INSERT INTO pagamento_sinal (agendamento_id, valor, id_pix, status, pago_em)
SELECT id, 22.50, 'pix-exemplo-0001', 'PAGO', TIMESTAMPTZ '2026-12-15 18:05-03' FROM falta;

INSERT INTO usuario_painel (salao_id, profissional_id, email, perfil) VALUES
    (1, NULL, 'gerente@esquina.com.br', 'GERENTE'),
    (1, 1,    'rafael@esquina.com.br',  'PROFISSIONAL'),
    (1, 2,    'thiago@esquina.com.br',  'PROFISSIONAL'),
    (1, 3,    'marcos@esquina.com.br',  'PROFISSIONAL');

SELECT setval('salao_id_seq', (SELECT max(id) FROM salao));
SELECT setval('servico_id_seq', (SELECT max(id) FROM servico));
SELECT setval('profissional_id_seq', (SELECT max(id) FROM profissional));
SELECT setval('cliente_id_seq', (SELECT max(id) FROM cliente));

-- Fences of the example (section 16) and of the simulator: the planned route of truck 1042 from the
-- distribution center in Contagem (MG) to Vitoria (ES), by BR-381 and BR-262, simplified to its main
-- towns; the distribution center as a BASE area; and a RISCO area on the BR-381 stretch.
INSERT INTO cerca_rota (id, nome, veiculo_id, trajeto, metade_largura_m, criada_por, criada_em) VALUES (
    '8f0c2a4e-1042-4a42-9a42-000000001042', 'Contagem-Vitoria (BR-381/BR-262)', 1042,
    ST_GeogFromText('SRID=4326;LINESTRING(-44.0539 -19.9321, -43.9386 -19.9191, -43.8065 -19.8858,'
        || ' -43.1735 -19.8126, -42.6464 -20.2286, -42.4772 -20.3014, -42.0336 -20.2578,'
        || ' -41.5104 -20.2343, -41.1350 -20.3394, -40.3128 -20.3155)'),
    1000, 'gestor', now());

INSERT INTO cerca_area (id, nome, tipo, area, criada_por, criada_em) VALUES (
    '3b1d6c10-0000-4b00-8b00-00000000c0d0', 'Centro de distribuicao Contagem', 'BASE',
    ST_GeogFromText('SRID=4326;POLYGON((-44.0569 -19.9351, -44.0509 -19.9351, -44.0509 -19.9291,'
        || ' -44.0569 -19.9291, -44.0569 -19.9351))'),
    'gestor', now());

INSERT INTO cerca_area (id, nome, tipo, area, criada_por, criada_em) VALUES (
    '5e2f7d20-0000-4c00-8c00-0000000000a1', 'BR-381, trecho de serra com historico de roubo de carga', 'RISCO',
    ST_GeogFromText('SRID=4326;POLYGON((-43.62 -19.88, -43.52 -19.88, -43.52 -19.82, -43.62 -19.82,'
        || ' -43.62 -19.88))'),
    'gestor', now());

-- Fictitious data. Stores 12 to 15 and their Arteris stock are the ones of section 18.2.
INSERT INTO loja VALUES
    (12, 'Balcão Aldeota',    -3.739074, -38.491349),
    (13, 'Balcão Varjota',    -3.727757, -38.485610),
    (14, 'Balcão Meireles',   -3.717910, -38.485779),
    (15, 'Balcão Papicu',     -3.740257, -38.466985),
    (16, 'Balcão Messejana',  -3.843479, -38.483220),
    (40, 'Balcão Tirol',      -5.800100, -35.198900),
    (60, 'Balcão Tambaú',     -7.115500, -34.824700);

INSERT INTO produto VALUES
    ('7891000100103', 'Arteris 50 mg, 30 comprimidos', 'Losartana Potássica', 'Arteris',
     'pressão alta, hipertensão', 'N', 'S', 'N', 1, 'F-0031'),
    ('7891000100202', 'Protetor solar FPS 50, 200 ml', NULL, 'Solare',
     'sol, praia, queimadura', 'N', 'N', 'N', 1, 'F-0112'),
    ('7891000100301', 'Dipirona Sódica 500 mg, cartela com 10', 'Dipirona Monoidratada', 'Genérico Balcão',
     'dor de cabeça, febre', 'N', 'N', 'S', 10, 'F-0007'),
    ('7891000100400', 'Ácido Acetilsalicílico 100 mg, 30 comprimidos', 'Ácido Acetilsalicílico', 'Genérico Balcão',
     'dor, febre, prevenção cardiovascular', 'N', 'N', 'N', 1, 'F-0007'),
    ('7891000100509', 'Amoxicilina 500 mg, 21 cápsulas', 'Amoxicilina Tri-hidratada', 'Genérico Balcão',
     'infecção bacteriana', 'A', 'S', 'N', 1, 'F-0007'),
    ('7891000100608', 'Serenil 2 mg, 30 comprimidos', 'Clonazepam', 'Serenil',
     'ansiedade', 'C', 'S', 'N', 1, 'F-0044'),
    ('7891000100707', 'Vitamina C 1 g, 10 comprimidos efervescentes', 'Ácido Ascórbico', 'Vitalis',
     'gripe, imunidade, resfriado', 'N', 'N', 'N', 1, 'F-0090');

INSERT INTO preco VALUES
    ('7891000100103', 89.9000),
    ('7891000100202', 49.9000),
    ('7891000100301', 6.4912),
    ('7891000100400', 11.9000),
    ('7891000100509', 38.7501),
    ('7891000100608', 24.3000),
    ('7891000100707', 17.4900);

INSERT INTO estoque_loja (cd_loja, cd_ean, qt_atual)
SELECT l.cd_loja, p.cd_ean, CASE WHEN p.fl_fracionado = 'S' THEN 8 ELSE 40 END
  FROM loja l CROSS JOIN produto p;

UPDATE estoque_loja SET qt_atual = v.qt
  FROM (VALUES (12, 7), (13, 1), (14, 4), (15, 13)) AS v(loja, qt)
 WHERE cd_loja = v.loja AND cd_ean = '7891000100103';

-- Test users: the password is the login.
INSERT INTO usuario VALUES
    ('0d5f1c3a-7c1e-4b57-9a55-000000000001', 'juliana',  crypt('juliana',  gen_salt('bf')), 'Juliana Nogueira', 'CLIENTE', '52998224725', NULL, NULL),
    ('0d5f1c3a-7c1e-4b57-9a55-000000000002', 'renata',   crypt('renata',   gen_salt('bf')), 'Renata Farias',    'CLIENTE', '11144477735', NULL, NULL),
    ('0d5f1c3a-7c1e-4b57-9a55-000000000003', 'bruno',    crypt('bruno',    gen_salt('bf')), 'Bruno Teles',      'BALCONISTA',   NULL, 12, NULL),
    ('0d5f1c3a-7c1e-4b57-9a55-000000000004', 'fernanda', crypt('fernanda', gen_salt('bf')), 'Fernanda Lima',    'FARMACEUTICO', NULL, 12, 'CRF-CE 4821'),
    ('0d5f1c3a-7c1e-4b57-9a55-000000000005', 'marcos',   crypt('marcos',   gen_salt('bf')), 'Marcos Prado',     'FARMACEUTICO', NULL, 14, 'CRF-CE 5190');

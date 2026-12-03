-- Fictional sample data (section 18), loaded only by the dev profile.
-- Ids come from the identity columns, so later inserts keep working.

INSERT INTO restaurante (nome, cnpj, categoria, latitude, longitude, raio_entrega_km, pedido_minimo, taxa_base,
                         valor_por_km, abertura, fechamento, nota_media, total_avaliacoes)
VALUES ('Brasa Burger', '11222333000181', 'LANCHES', -19.938500, -43.934300, 7.00, 25.00, 5.00, 1.20,
        '18:00', '02:00', 4.7, 120),
       ('Sushi Kaze', '22333444000172', 'JAPONESA', -19.933000, -43.930000, 5.00, 60.00, 6.90, 1.50,
        '11:30', '23:00', 4.8, 85),
       ('Cantina Pampulha', '33444555000163', 'ITALIANA', -19.858000, -43.968000, 10.00, 40.00, 4.00, 1.20,
        '11:00', '15:00', 4.5, 64);

INSERT INTO item_cardapio (restaurante_id, nome, descricao, categoria, preco, disponivel)
VALUES ((SELECT id FROM restaurante WHERE cnpj = '11222333000181'), 'Smash Duplo',
        'Dois blends de 90 g, queijo cheddar e molho da casa', 'Burgers', 34.90, TRUE),
       ((SELECT id FROM restaurante WHERE cnpj = '11222333000181'), 'Smash Simples',
        'Um blend de 90 g, queijo cheddar e picles', 'Burgers', 26.90, TRUE),
       ((SELECT id FROM restaurante WHERE cnpj = '11222333000181'), 'Batata Rústica',
        'Porção de 300 g com alecrim', 'Acompanhamentos', 16.50, TRUE),
       ((SELECT id FROM restaurante WHERE cnpj = '11222333000181'), 'Milkshake de Doce de Leite',
        '500 ml', 'Bebidas', 19.90, FALSE),
       ((SELECT id FROM restaurante WHERE cnpj = '22333444000172'), 'Combo 20 peças',
        'Sashimi, niguiri e uramaki', 'Combinados', 79.90, TRUE),
       ((SELECT id FROM restaurante WHERE cnpj = '22333444000172'), 'Temaki Salmão',
        'Salmão, cream cheese e cebolinha', 'Temakis', 32.00, TRUE),
       ((SELECT id FROM restaurante WHERE cnpj = '33444555000163'), 'Lasanha à Bolonhesa',
        'Massa fresca e molho de carne', 'Massas', 52.00, TRUE),
       ((SELECT id FROM restaurante WHERE cnpj = '33444555000163'), 'Nhoque ao Sugo',
        'Nhoque de batata com molho de tomate', 'Massas', 44.00, TRUE);

INSERT INTO cliente (nome, email, telefone)
VALUES ('Ana Souza', 'ana.souza@exemplo.com', '31999990000');

INSERT INTO endereco (cliente_id, apelido, logradouro, numero, bairro, cidade, cep, latitude, longitude)
VALUES ((SELECT id FROM cliente WHERE email = 'ana.souza@exemplo.com'), 'PUC Minas', 'Av. Dom José Gaspar', '500',
        'Coração Eucarístico', 'Belo Horizonte', '30535901', -19.922800, -43.992500),
       ((SELECT id FROM cliente WHERE email = 'ana.souza@exemplo.com'), 'Centro', 'Praça Sete de Setembro', 's/n',
        'Centro', 'Belo Horizonte', '30130000', -19.919100, -43.938600);

INSERT INTO cupom (codigo, tipo, valor, valor_maximo_desconto, pedido_minimo, valido_ate, limite_usos)
VALUES ('BEMVINDO10', 'PERCENTUAL', 10.00, 15.00, 30.00, TIMESTAMP WITH TIME ZONE '2027-12-31 23:59:59-03:00', 1000),
       ('FRETEGRATIS', 'FRETE_GRATIS', NULL, NULL, 50.00, TIMESTAMP WITH TIME ZONE '2027-06-30 23:59:59-03:00', 500),
       ('DESCONTO5', 'VALOR_FIXO', 5.00, NULL, 20.00, TIMESTAMP WITH TIME ZONE '2027-03-31 23:59:59-03:00', 200);

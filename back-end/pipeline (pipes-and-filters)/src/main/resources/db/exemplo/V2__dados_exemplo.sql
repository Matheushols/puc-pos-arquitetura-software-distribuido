-- Sample data for the dev profile only: the scenario of section 14 (Torra Mineira Cafés Especiais).
-- Aliases and rule texts are stored normalized, as the application stores them.

INSERT INTO conta_bancaria (apelido, codigo_banco, agencia, numero, csv_separador, csv_linhas_ignoradas,
                            csv_coluna_data, csv_coluna_historico, csv_coluna_valor, csv_formato_data, csv_codificacao)
VALUES ('Banco Horizonte - CC 12345-6', '999', '0001', '12345-6', ';', 1, 1, 2, 3, 'dd/MM/yyyy', 'windows-1252');

INSERT INTO contato (nome, tipo) VALUES
    ('Café do Ponto', 'CLIENTE'),
    ('Padaria Bom Grão', 'CLIENTE'),
    ('Empório Sabor', 'CLIENTE'),
    ('Hotel Mirante', 'CLIENTE'),
    ('Fazenda Serra Azul', 'FORNECEDOR'),
    ('Companhia de Energia', 'FORNECEDOR');

INSERT INTO nome_no_extrato (contato_id, texto_normalizado) VALUES
    (1, 'CAFE DO PONTO'),
    (2, 'PADARIA BOM GRAO'),
    (2, 'BOM GRAO'),
    (3, 'EMPORIO SABOR'),
    (4, 'HOTEL MIRANTE'),
    (5, 'SERRA AZUL'),
    (6, 'ENERGIA ELETRICA');

INSERT INTO titulo (contato_id, tipo, descricao, categoria, valor, vencimento, status) VALUES
    (1, 'RECEBER', 'NF 1021 – 10 kg blend da casa', 'Receita de vendas', 1250.00, DATE '2026-11-10', 'ABERTO'),
    (2, 'RECEBER', 'NF 1022 – 8 kg espresso', 'Receita de vendas', 890.00, DATE '2026-11-11', 'ABERTO'),
    (3, 'RECEBER', 'NF 1023 – 8 kg espresso', 'Receita de vendas', 890.00, DATE '2026-11-12', 'ABERTO'),
    (4, 'RECEBER', 'NF 1024 – contrato mensal', 'Receita de vendas', 2300.00, DATE '2026-11-13', 'ABERTO'),
    (5, 'PAGAR', '2 sacas de café verde', 'Matéria-prima', 3480.00, DATE '2026-11-10', 'ABERTO'),
    (6, 'PAGAR', 'Conta de luz de outubro', 'Energia elétrica', 612.35, DATE '2026-11-12', 'ABERTO');

INSERT INTO regra_categorizacao (texto, sentido, categoria, prioridade, registrar_sem_titulo) VALUES
    ('TARIFA', 'DEBITO', 'Despesas bancárias', 1, TRUE),
    ('ENERGIA', 'DEBITO', 'Energia elétrica', 2, FALSE),
    ('SERRA AZUL', 'DEBITO', 'Matéria-prima', 3, FALSE),
    ('PIX RECEBIDO', 'CREDITO', 'Receita de vendas', 4, FALSE),
    ('TED RECEBIDA', 'CREDITO', 'Receita de vendas', 5, FALSE);

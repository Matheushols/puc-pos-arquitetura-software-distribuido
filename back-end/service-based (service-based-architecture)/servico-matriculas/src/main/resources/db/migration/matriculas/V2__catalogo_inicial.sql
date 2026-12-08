-- The two units of section 15 and the four plans of RN01, offered in both units.
INSERT INTO comum.unidade (nome, cidade, fuso_horario) VALUES
    ('Savassi',  'Belo Horizonte', 'America/Sao_Paulo'),
    ('Pampulha', 'Belo Horizonte', 'America/Sao_Paulo');

INSERT INTO plano (nome, valor_mensal, meses_fidelidade, abrangencia, faixa_horario) VALUES
    ('Mensal Unidade',  129.90,  0, 'UNIDADE', 'LIVRE'),
    ('Trimestral Rede', 119.90,  3, 'REDE',    'LIVRE'),
    ('Anual Rede',       99.90, 12, 'REDE',    'LIVRE'),
    ('Fora do Pico',     79.90,  0, 'UNIDADE', 'FORA_DO_PICO');

INSERT INTO plano_unidade (plano_id, unidade_id)
SELECT p.id, u.id FROM plano p CROSS JOIN comum.unidade u;

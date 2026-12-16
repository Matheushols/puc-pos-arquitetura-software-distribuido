-- Section 19.6: the Ipê Amarelo building of section 15, its 24 units and the expenses of December 2026.
-- Names and e-mail addresses are fictitious.

insert into condominio (id, nome, cidade, fundo_reserva_pct, dia_vencimento, multa_pct, juros_mes_pct)
values ('ipe', 'Edifício Ipê Amarelo', 'Belo Horizonte', 10, 5, 2, 1);

insert into unidade (id, condominio_id, identificacao, fracao_num, fracao_den)
select gen_random_uuid(), 'ipe', identificacao, fracao_num, 28
from (values ('101', 1), ('102', 1), ('103', 1), ('104', 1),
             ('201', 1), ('202', 1), ('203', 1), ('204', 1),
             ('301', 1), ('302', 1), ('303', 1), ('304', 1),
             ('401', 1), ('402', 1), ('403', 1), ('404', 1),
             ('501', 1), ('502', 1), ('503', 1), ('504', 1),
             ('1101', 2), ('1102', 2), ('1201', 2), ('1202', 2)) as u (identificacao, fracao_num);

insert into condomino (id, unidade_id, nome, email, papel)
select gen_random_uuid(), u.id, c.nome, 'morador' || c.identificacao || '@exemplo.com', 'PROPRIETARIO'
from (values ('101', 'Ana Souza'), ('102', 'Bruno Lima'), ('103', 'Carla Mendes'), ('104', 'Daniel Rocha'),
             ('201', 'Elisa Martins'), ('202', 'Fábio Costa'), ('203', 'Gabriela Nunes'),
             ('204', 'Henrique Alves'), ('301', 'Isabela Ramos'), ('302', 'João Pereira'),
             ('303', 'Karina Duarte'), ('304', 'Lucas Ferreira'), ('401', 'Mariana Teixeira'),
             ('402', 'Nicolas Barros'), ('403', 'Olívia Cardoso'), ('404', 'Paulo Moreira'),
             ('501', 'Queila Santos'), ('502', 'Rafael Gomes'), ('503', 'Sílvia Araújo'),
             ('504', 'Tiago Ribeiro'), ('1101', 'Úrsula Campos'), ('1102', 'Vítor Azevedo'),
             ('1201', 'Wanda Freitas'), ('1202', 'Yuri Monteiro')) as c (identificacao, nome)
join unidade u on u.condominio_id = 'ipe' and u.identificacao = c.identificacao;

insert into despesa (id, condominio_id, competencia, categoria, descricao, valor)
values (gen_random_uuid(), 'ipe', '2026-12', 'AGUA_ESGOTO', 'Água e esgoto', 3850.00),
       (gen_random_uuid(), 'ipe', '2026-12', 'ENERGIA', 'Energia das áreas comuns', 1420.00),
       (gen_random_uuid(), 'ipe', '2026-12', 'PORTARIA', 'Portaria 24 horas', 8900.00),
       (gen_random_uuid(), 'ipe', '2026-12', 'LIMPEZA', 'Limpeza', 2600.00),
       (gen_random_uuid(), 'ipe', '2026-12', 'MANUTENCAO', 'Manutenção do elevador', 980.00),
       (gen_random_uuid(), 'ipe', '2026-12', 'SEGURO', 'Seguro predial (parcela)', 450.00),
       (gen_random_uuid(), 'ipe', '2026-12', 'ADMINISTRACAO', 'Administração', 400.00);

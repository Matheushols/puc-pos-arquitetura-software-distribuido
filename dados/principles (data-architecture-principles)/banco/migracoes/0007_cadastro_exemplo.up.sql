-- Fictional master data. In production it would come from the producer registry.
insert into operacional.produtor (id, nome) values (1042, 'Geraldo'), (1043, 'Aparecida');
insert into operacional.fazenda (id, produtor_id, nome, municipio, rota_id) values
    (1042, 1042, 'Fazenda do Geraldo', 'Carmo de Minas', 7),
    (1043, 1043, 'Fazenda da Aparecida', 'Cristina', 8);
insert into operacional.tanque (id, fazenda_id, capacidade_litros) values (1, 1042, 2000), (2, 1043, 1000);

-- Development profile only: the store of section 15.1 ready to quote, with the three carriers on
-- and free shipping from R$ 200.00 for home delivery. The installed plugins are inserted here because
-- plugin_ativo references them; the application refreshes these rows when it starts.

insert into plugin_instalado (id, nome, versao, versao_contrato, carregado_em) values
    ('rota-postal', 'Rota Postal', '1.0.0', '1.0', current_timestamp),
    ('jato-expresso', 'Jato Expresso', '1.0.0', '1.0', current_timestamp),
    ('ponto-retira', 'Ponto Retira', '1.0.0', '1.0', current_timestamp);

insert into loja (nome, cnpj, cep_origem) values ('Flor de Ipê Cosméticos Naturais', '12345678000199', '30130000');

insert into plugin_ativo (loja_id, plugin_id, ativo, configuracao_json, ativado_em)
select id, 'rota-postal', true,
       '{"tabela.LOCAL":"15.90;18.90;26.90;39.90;3.50","tabela.NACIONAL":"29.90;36.50;52.90;84.90;7.50","tabela.REGIONAL":"22.90;27.50;38.90;59.90;5.00","ufsVizinhas":"SP,RJ,ES,BA,GO,DF"}',
       current_timestamp
from loja where cnpj = '12345678000199';

insert into plugin_ativo (loja_id, plugin_id, ativo, configuracao_json, ativado_em)
select id, 'jato-expresso', true,
       '{"fatorRodoviario":"1.3","kmPorDiaUtil":"800","pesoMaximoKg":"10","taxaBase":"18.00","valorPorKg":"2.50","valorPorKm":"0.035"}',
       current_timestamp
from loja where cnpj = '12345678000199';

insert into plugin_ativo (loja_id, plugin_id, ativo, configuracao_json, ativado_em)
select id, 'ponto-retira', true, '{"cidadesComPonto":"Belo Horizonte/MG; Salvador/BA; Vitória/ES; Rio de Janeiro/RJ"}',
       current_timestamp
from loja where cnpj = '12345678000199';

insert into regra_frete_gratis (loja_id, valor_minimo, modalidade, ativa)
select id, 200.00, 'DOMICILIO', true from loja where cnpj = '12345678000199';

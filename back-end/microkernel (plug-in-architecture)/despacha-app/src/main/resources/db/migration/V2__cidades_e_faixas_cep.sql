-- ZIP range table kept by the platform administrator (RN04): every state capital and a few
-- inland cities. Simplified ranges; Belo Horizonte, Montes Claros and Salvador follow section 15.1.

insert into cidade (nome, uf, capital, latitude, longitude) values
    ('São Paulo', 'SP', true, -23.550500, -46.633300),
    ('Campinas', 'SP', false, -22.905600, -47.060800),
    ('Rio de Janeiro', 'RJ', true, -22.906800, -43.172900),
    ('Vitória', 'ES', true, -20.315500, -40.312800),
    ('Belo Horizonte', 'MG', true, -19.916700, -43.934500),
    ('Juiz de Fora', 'MG', false, -21.764200, -43.350300),
    ('Uberlândia', 'MG', false, -18.918600, -48.277200),
    ('Montes Claros', 'MG', false, -16.728200, -43.857800),
    ('Salvador', 'BA', true, -12.971400, -38.501400),
    ('Feira de Santana', 'BA', false, -12.266400, -38.966300),
    ('Aracaju', 'SE', true, -10.947200, -37.073100),
    ('Recife', 'PE', true, -8.047600, -34.877000),
    ('Maceió', 'AL', true, -9.665800, -35.735000),
    ('João Pessoa', 'PB', true, -7.119500, -34.845000),
    ('Natal', 'RN', true, -5.794500, -35.211000),
    ('Fortaleza', 'CE', true, -3.731900, -38.526700),
    ('Teresina', 'PI', true, -5.089200, -42.801900),
    ('São Luís', 'MA', true, -2.530700, -44.302800),
    ('Belém', 'PA', true, -1.455800, -48.490200),
    ('Macapá', 'AP', true, 0.034900, -51.069400),
    ('Manaus', 'AM', true, -3.119000, -60.021700),
    ('Boa Vista', 'RR', true, 2.823500, -60.675800),
    ('Rio Branco', 'AC', true, -9.974700, -67.824300),
    ('Brasília', 'DF', true, -15.793900, -47.882800),
    ('Goiânia', 'GO', true, -16.686900, -49.264800),
    ('Porto Velho', 'RO', true, -8.761900, -63.903900),
    ('Palmas', 'TO', true, -10.249100, -48.324300),
    ('Cuiabá', 'MT', true, -15.601000, -56.097400),
    ('Campo Grande', 'MS', true, -20.469700, -54.620100),
    ('Curitiba', 'PR', true, -25.428400, -49.273300),
    ('Florianópolis', 'SC', true, -27.595400, -48.548000),
    ('Porto Alegre', 'RS', true, -30.034600, -51.217700);

insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '01000000', '05999999' from cidade where nome = 'São Paulo' and uf = 'SP';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '08000000', '08499999' from cidade where nome = 'São Paulo' and uf = 'SP';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '13000000', '13139999' from cidade where nome = 'Campinas' and uf = 'SP';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '20000000', '23799999' from cidade where nome = 'Rio de Janeiro' and uf = 'RJ';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '29000000', '29099999' from cidade where nome = 'Vitória' and uf = 'ES';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '30000000', '31999999' from cidade where nome = 'Belo Horizonte' and uf = 'MG';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '36000000', '36099999' from cidade where nome = 'Juiz de Fora' and uf = 'MG';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '38400000', '38415999' from cidade where nome = 'Uberlândia' and uf = 'MG';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '39400000', '39409999' from cidade where nome = 'Montes Claros' and uf = 'MG';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '40000000', '42599999' from cidade where nome = 'Salvador' and uf = 'BA';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '44000000', '44099999' from cidade where nome = 'Feira de Santana' and uf = 'BA';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '49000000', '49098999' from cidade where nome = 'Aracaju' and uf = 'SE';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '50000000', '52999999' from cidade where nome = 'Recife' and uf = 'PE';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '57000000', '57099999' from cidade where nome = 'Maceió' and uf = 'AL';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '58000000', '58099999' from cidade where nome = 'João Pessoa' and uf = 'PB';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '59000000', '59139999' from cidade where nome = 'Natal' and uf = 'RN';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '60000000', '61599999' from cidade where nome = 'Fortaleza' and uf = 'CE';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '64000000', '64099999' from cidade where nome = 'Teresina' and uf = 'PI';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '65000000', '65109999' from cidade where nome = 'São Luís' and uf = 'MA';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '66000000', '66999999' from cidade where nome = 'Belém' and uf = 'PA';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '68900000', '68914999' from cidade where nome = 'Macapá' and uf = 'AP';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '69000000', '69099999' from cidade where nome = 'Manaus' and uf = 'AM';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '69300000', '69339999' from cidade where nome = 'Boa Vista' and uf = 'RR';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '69900000', '69923999' from cidade where nome = 'Rio Branco' and uf = 'AC';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '70000000', '72799999' from cidade where nome = 'Brasília' and uf = 'DF';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '73000000', '73699999' from cidade where nome = 'Brasília' and uf = 'DF';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '74000000', '74899999' from cidade where nome = 'Goiânia' and uf = 'GO';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '76800000', '76834999' from cidade where nome = 'Porto Velho' and uf = 'RO';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '77000000', '77299999' from cidade where nome = 'Palmas' and uf = 'TO';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '78000000', '78109999' from cidade where nome = 'Cuiabá' and uf = 'MT';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '79000000', '79129999' from cidade where nome = 'Campo Grande' and uf = 'MS';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '80000000', '82999999' from cidade where nome = 'Curitiba' and uf = 'PR';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '88000000', '88099999' from cidade where nome = 'Florianópolis' and uf = 'SC';
insert into faixa_cep (cidade_id, cep_inicio, cep_fim) select id, '90000000', '91999999' from cidade where nome = 'Porto Alegre' and uf = 'RS';

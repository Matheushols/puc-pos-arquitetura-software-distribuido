-- Each price table is a new migration, so its history stays in Git (P9). Bands go up to "ate"; the last one has no limit.
insert into operacional.tabela_preco (versao, vigente_desde, aprovada_por, regras) values
('2027-01', '2027-01-01', 'Gerente Financeiro', '{
  "precoBase": "2.40",
  "gordura":  {"referencia": "3.50", "passo": "0.1", "valorPorPasso": "0.02"},
  "proteina": {"referencia": "3.10", "passo": "0.1", "valorPorPasso": "0.03"},
  "ccs": [{"ate": 200, "valor": "0.04"}, {"ate": 400, "valor": "0.02"}, {"ate": 500, "valor": "0.00"}, {"valor": "-0.04"}],
  "cbt": [{"ate": 100, "valor": "0.03"}, {"ate": 300, "valor": "0.00"}, {"valor": "-0.05"}]
}');

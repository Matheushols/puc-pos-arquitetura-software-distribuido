-- Fictitious values, chosen for the example of section 19. Not for real billing.
INSERT INTO compensacao.tarifa_vigencia (distribuidora, vigente_desde, total_por_kwh, fio_b_por_kwh)
VALUES ('Norte Energia', '2026-05-28', 0.95, 0.30);

INSERT INTO compensacao.regra_de_vigencia (distribuidora, regra)
VALUES ('Norte Energia', 'PROPORCIONAL_AOS_DIAS');

-- RN06. From 2029 on the law leaves the rule to the regulator: without a row, the closing stops and asks for one.
INSERT INTO compensacao.marco_da_transicao (conectada_apos) VALUES ('2023-01-07');
INSERT INTO compensacao.transicao_fio_b (ano, percentual_nao_compensado)
VALUES (2023, 15), (2024, 30), (2025, 45), (2026, 60), (2027, 75), (2028, 90);

-- RN07.
INSERT INTO compensacao.desconto_da_assinatura (vigente_desde, percentual) VALUES ('2026-01-01', 15);

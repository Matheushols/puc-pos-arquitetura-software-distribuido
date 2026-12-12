-- Undo what a test did, keeping the sample data of V3 (created before 2026-12-18).
DELETE FROM pagamento_sinal WHERE id_pix <> 'pix-exemplo-0001';
DELETE FROM agendamento WHERE criado_em >= TIMESTAMPTZ '2026-12-18 00:00-03';
UPDATE agendamento SET status = 'CONFIRMADO', lembrete_enviado_em = NULL
 WHERE inicio >= TIMESTAMPTZ '2026-12-19 00:00-03' AND inicio < TIMESTAMPTZ '2026-12-20 00:00-03';
DELETE FROM bloqueio;
DELETE FROM usuario_painel WHERE salao_id <> 1;
DELETE FROM jornada;
DELETE FROM profissional_servico WHERE profissional_id NOT IN (1, 2, 3) OR servico_id NOT IN (1, 2, 3, 4);
DELETE FROM cliente WHERE id > 21;
DELETE FROM servico WHERE id NOT IN (1, 2, 3, 4);
DELETE FROM profissional WHERE id NOT IN (1, 2, 3);
DELETE FROM salao WHERE id <> 1;
INSERT INTO profissional_servico (profissional_id, servico_id)
SELECT p.id, s.id FROM profissional p, servico s WHERE TRUE ON CONFLICT DO NOTHING;
INSERT INTO jornada (profissional_id, dia_semana, inicio, fim, pausa_inicio, pausa_fim)
SELECT j.profissional_id, d.dia, j.inicio, j.fim, j.pausa_inicio, j.pausa_fim
FROM (VALUES
        (1, TIME '09:00', TIME '17:00', TIME '12:00', TIME '13:00'),
        (2, TIME '09:00', TIME '14:00', NULL,         NULL),
        (3, TIME '10:00', TIME '18:00', TIME '13:00', TIME '14:00')
     ) AS j (profissional_id, inicio, fim, pausa_inicio, pausa_fim)
CROSS JOIN generate_series(2, 6) AS d (dia);
UPDATE servico SET ativo = TRUE,
       preco = CASE id WHEN 1 THEN 50.00 WHEN 2 THEN 35.00 WHEN 3 THEN 75.00 ELSE 60.00 END;
UPDATE profissional SET ativo = TRUE;
UPDATE salao SET slug = 'esquina', nome = 'Barbearia Esquina', antecedencia_minima_min = 60, janela_dias = 30;

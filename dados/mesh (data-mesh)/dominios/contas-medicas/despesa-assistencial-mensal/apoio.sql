-- Lê a origem, e não o resultado: um plano que sumiu da transformação precisa aparecer aqui.
CREATE VIEW planos_ativos_12m AS
SELECT p.plano_id, strftime(m.inicio, '%Y-%m') AS competencia
FROM origem.plano p
CROSS JOIN range(date_trunc('month', getvariable('hoje'))::TIMESTAMP - INTERVAL 12 MONTH, date_trunc('month', getvariable('hoje'))::TIMESTAMP, INTERVAL 1 MONTH) m (inicio)
WHERE p.situacao = 'ATIVO'

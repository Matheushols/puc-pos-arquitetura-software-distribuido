-- Um beneficiário conta no mês em que estava ativo no último dia.
WITH meses AS (
  SELECT strftime(inicio, '%Y-%m') AS competencia, last_day(inicio) AS fim
  FROM range(TIMESTAMP '2026-01-01', date_trunc('month', getvariable('hoje'))::TIMESTAMP, INTERVAL 1 MONTH) t (inicio)
)
SELECT b.plano_id, m.competencia, COUNT(*) AS vidas
FROM origem.beneficiario b
JOIN meses m ON b.entrada <= m.fim AND (b.saida IS NULL OR b.saida > m.fim)
GROUP BY ALL

SELECT plano_id, competencia, CAST(SUM(valor) AS DECIMAL(14, 2)) AS receita_faturada
FROM origem.fatura
WHERE situacao = 'FATURADA' AND competencia < strftime(getvariable('hoje'), '%Y-%m')
GROUP BY ALL

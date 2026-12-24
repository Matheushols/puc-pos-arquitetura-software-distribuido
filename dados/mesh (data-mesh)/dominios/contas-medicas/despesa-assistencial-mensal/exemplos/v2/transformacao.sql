WITH eventos AS (
  SELECT plano_id, tipo_despesa, valor_pago, strftime(atendido_em, '%Y-%m') AS competencia,
         -- RN02: conta o mês do atendimento, e não o do pagamento.
         date_diff('day', last_day(atendido_em), recebido_em) AS atraso,
         date_diff('day', last_day(atendido_em), getvariable('hoje')) AS idade
  FROM origem.evento
),
-- Como as contas chegaram nas competências encerradas (RN03: 90 dias).
chegada AS (
  SELECT atraso, SUM(valor_pago) AS valor FROM eventos WHERE idade >= 90 GROUP BY atraso
),
-- Quanto costuma ter chegado na idade que cada competência aberta tem hoje.
completude AS (
  SELECT a.competencia, ROUND(SUM(c.valor) FILTER (WHERE c.atraso <= a.idade) / SUM(c.valor), 2) AS estimada
  FROM (SELECT DISTINCT competencia, idade FROM eventos WHERE idade < 90) a CROSS JOIN chegada c
  GROUP BY a.competencia
)
SELECT e.plano_id, e.competencia, e.tipo_despesa,
       CAST(SUM(e.valor_pago) AS DECIMAL(14, 2)) AS valor_liquido_pago,
       e.idade < 90 AS competencia_aberta,
       CASE WHEN e.idade < 90 THEN CAST(ANY_VALUE(c.estimada) AS DECIMAL(3, 2)) ELSE 1.00 END AS completude_estimada
FROM eventos e
LEFT JOIN completude c USING (competencia)
GROUP BY e.plano_id, e.competencia, e.tipo_despesa, e.idade

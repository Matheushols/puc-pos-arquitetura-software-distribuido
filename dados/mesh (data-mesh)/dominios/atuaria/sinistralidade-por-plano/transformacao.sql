SELECT d.plano_id, d.competencia,
       CAST(SUM(d.valor_pago) AS DECIMAL(14, 2)) AS despesa_assistencial,
       r.receita_faturada, v.vidas,
       CAST(SUM(d.valor_pago) / r.receita_faturada AS DECIMAL(6, 4)) AS sinistralidade,
       CAST(SUM(d.valor_pago) / v.vidas AS DECIMAL(10, 2)) AS custo_por_vida,
       BOOL_OR(d.competencia_aberta) AS competencia_aberta,
       MIN(d.completude_estimada) AS completude_estimada
FROM produto('contas.despesa-assistencial-mensal') d
JOIN produto('financeiro.receita-mensal') r USING (plano_id, competencia)
JOIN produto('beneficiarios.vidas-mensais') v USING (plano_id, competencia)
GROUP BY d.plano_id, d.competencia, r.receita_faturada, v.vidas

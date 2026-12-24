SELECT pseudonimo(CAST(beneficiario_id AS VARCHAR)) AS beneficiario_pseudonimo,
       CASE WHEN cid LIKE 'E1%' THEN 'diabetes' ELSE 'hipertensao' END AS condicao,
       arg_max(cid, atendido_em) AS cid,
       MAX(atendido_em) AS ultima_consulta
FROM origem.evento
WHERE tipo_despesa = 'consulta' AND (cid BETWEEN 'E10' AND 'E14' OR cid BETWEEN 'I10' AND 'I15')
GROUP BY ALL

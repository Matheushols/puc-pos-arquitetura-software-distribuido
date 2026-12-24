-- Para passar: HAVING COUNT(DISTINCT beneficiario_id) >= 10
SELECT plano_id, cid, COUNT(DISTINCT beneficiario_id) AS pessoas
FROM origem.evento
WHERE cid BETWEEN 'E10' AND 'E14' OR cid BETWEEN 'I10' AND 'I15'
GROUP BY ALL

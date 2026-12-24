SELECT id AS pedido_id, pseudonimo(CAST(beneficiario_id AS VARCHAR)) AS beneficiario_pseudonimo, prestador_id, procedimento,
       situacao, pedido_em, date_diff('day', pedido_em, respondido_em) AS dias_para_responder
FROM origem.pedido

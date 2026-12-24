SELECT id AS evento_id, guia, strftime(atendido_em, '%Y-%m') AS competencia, plano_id,
       pseudonimo(CAST(beneficiario_id AS VARCHAR)) AS beneficiario_pseudonimo, prestador_id, tipo_despesa, procedimento,
       atendido_em, valor_cobrado, valor_glosado, valor_pago
FROM origem.evento

SELECT id AS prestador_id, nome AS razao_social, tipo, cidade, CAST(uf AS VARCHAR) AS uf,
       credenciado_em <= getvariable('hoje') AND (descredenciado_em IS NULL OR descredenciado_em > getvariable('hoje')) AS credenciado
FROM origem.prestador

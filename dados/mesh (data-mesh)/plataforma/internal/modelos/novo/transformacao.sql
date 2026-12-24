-- Leia o sistema de origem do domínio com origem.<tabela> e outros produtos com produto('dominio.nome').
-- getvariable('hoje') é a data de hoje, e pseudonimo(texto) troca um identificador por um código.
SELECT 'EXEMPLO' AS plano_id, strftime(getvariable('hoje'), '%Y-%m') AS competencia, 1 AS quantidade

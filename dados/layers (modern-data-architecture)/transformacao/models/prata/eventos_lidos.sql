{{ config(materialized='ephemeral') }}

{# Reads the payload of the bronze layer, gives types to the fields and says why an event is invalid. #}
WITH campos AS (
  SELECT
    evento_id,
    split_part(topico, '/', 4) AS tipo,
    split_part(topico, '/', 3) AS origem_id,
    -- Without an offset, the time is taken as local.
    TRY_CAST(payload->>'ocorrido_em' AS TIMESTAMPTZ) AS ocorrido_em,
    recebido_em,
    payload->>'viagem_id' AS viagem_id,
    payload->>'bicicleta_id' AS bicicleta_id,
    TRY_CAST(payload->>'latitude' AS DOUBLE) AS latitude,
    TRY_CAST(payload->>'longitude' AS DOUBLE) AS longitude,
    TRY_CAST(payload->>'bicicletas' AS INTEGER) AS bicicletas,
    TRY_CAST(payload->>'vagas' AS INTEGER) AS vagas,
    TRY_CAST(payload->>'nivel_pct' AS DOUBLE) AS nivel_pct,
    -- Only the electric bicycles of the new lot send it, since April 2027.
    TRY_CAST(payload->>'temperatura_bateria_c' AS DOUBLE) AS temperatura_bateria_c,
    payload->>'usuario_pseudonimo' AS usuario_pseudonimo,
    payload->>'plano' AS plano,
    payload->>'descricao' AS descricao
  FROM {{ source('bronze', 'eventos_brutos') }}
)

SELECT
  *,
  {{ dia_local('ocorrido_em') }} AS dia,
  ocorrido_em < recebido_em - INTERVAL {{ var('atraso_maximo_horas') }} HOUR AS atrasado,
  CASE
    WHEN evento_id IS NULL THEN 'sem evento_id'
    WHEN ocorrido_em IS NULL THEN 'sem horário'
    WHEN ocorrido_em > recebido_em + INTERVAL 5 MINUTE THEN 'horário no futuro'
    WHEN tipo IN ('gps', 'retirada', 'devolucao', 'viagem') AND viagem_id IS NULL THEN 'sem viagem_id'
    WHEN tipo = 'gps' AND (latitude BETWEEN -90 AND 90 AND longitude BETWEEN -180 AND 180) IS NOT TRUE THEN 'sem posição'
    WHEN tipo IN ('retirada', 'devolucao', 'defeito') AND bicicleta_id IS NULL THEN 'sem bicicleta_id'
    WHEN tipo = 'estado' AND (bicicletas >= 0 AND vagas >= 0) IS NOT TRUE THEN 'estado incompleto'
    WHEN tipo = 'bateria' AND (nivel_pct BETWEEN 0 AND 100) IS NOT TRUE THEN 'nível inválido'
    WHEN tipo = 'viagem' AND (usuario_pseudonimo IS NOT NULL AND plano IN ('avulso', 'assinante')) IS NOT TRUE THEN 'vínculo incompleto'
    WHEN tipo NOT IN ('gps', 'bateria', 'retirada', 'devolucao', 'estado', 'viagem', 'defeito') THEN 'tipo desconhecido'
  END AS motivo_invalido
FROM campos

{{ config(tags=['operacional'], meta={'troca': 'tudo'}) }}

{# Health of the data. The freshness is not here: the API calculates it, because this model would stop together with the platform. #}
WITH ultima_hora AS (
  SELECT origem_id, count(*) AS recebidos
  FROM {{ ref('eventos_lidos') }}
  WHERE motivo_invalido IS NULL AND NOT atrasado
    AND recebido_em > {{ agora() }} - INTERVAL 1 HOUR AND recebido_em <= {{ agora() }}
  GROUP BY origem_id
),

aceitos AS (
  SELECT origem_id, count(*) AS aceitos
  FROM {{ ref('eventos') }}
  WHERE recebido_em > {{ agora() }} - INTERVAL 1 HOUR AND recebido_em <= {{ agora() }}
    AND ocorrido_em >= recebido_em - INTERVAL {{ var('atraso_maximo_horas') }} HOUR
    AND dia >= CAST({{ local(agora()) }} AS DATE) - 1
  GROUP BY origem_id
),

duplicados AS (
  SELECT u.origem_id, u.recebidos - coalesce(a.aceitos, 0) AS repetidos, 100.0 * repetidos / u.recebidos AS taxa
  FROM ultima_hora AS u LEFT JOIN aceitos AS a USING (origem_id)
),

-- The same 15 minutes in each of the last 7 days.
volumes AS (
  SELECT n, count(b.recebido_em) AS eventos
  FROM range(0, 8) AS dias(n)
  LEFT JOIN {{ source('bronze', 'eventos_brutos') }} AS b
    ON b.recebido_em > {{ agora() }} - to_days(CAST(n AS INTEGER)) - INTERVAL 15 MINUTE
    AND b.recebido_em <= {{ agora() }} - to_days(CAST(n AS INTEGER))
    AND b.recebido_em > {{ agora() }} - INTERVAL 8 DAY
  GROUP BY n
),

gps AS (
  SELECT coalesce(100.0 * avg(CAST(NOT valido AS INTEGER)), 0) AS taxa
  FROM {{ ref('pontos_gps') }}
  WHERE instante > {{ agora() }} - INTERVAL 1 HOUR AND instante <= {{ agora() }}
    AND dia >= CAST({{ local(agora()) }} AS DATE) - 1
),

sinais AS (
  SELECT 'volume' AS sinal, NULL AS alvo, 'alerta' AS gravidade,
    100.0 * sum(eventos) FILTER (n = 0) / nullif(avg(eventos) FILTER (n > 0 AND eventos > 0), 0) AS valor, 50.0 AS limite,
    coalesce(valor < limite, false) AS fora, 'eventos dos últimos 15 minutos, em % da média do mesmo horário' AS descricao
  FROM volumes
  UNION ALL
  SELECT 'duplicados', origem_id, 'aviso', taxa, 5.0, true, 'estação ou bicicleta reenviando: % de eventos repetidos na última hora'
  -- One repeated message in ten is not an equipment sending everything again.
  FROM duplicados WHERE taxa > 5 AND repetidos >= 20
  UNION ALL
  SELECT 'gps_invalido', NULL, 'aviso', taxa, 2.0, taxa > 2, '% de pontos de GPS inválidos na última hora'
  FROM gps
)

SELECT
  sinal, alvo, round(valor, 1) AS valor, limite,
  CASE WHEN fora THEN gravidade ELSE 'ok' END AS situacao,
  descricao,
  {{ agora() }} AS medido_em,
  {{ execucao() }} AS atualizado_em
FROM sinais

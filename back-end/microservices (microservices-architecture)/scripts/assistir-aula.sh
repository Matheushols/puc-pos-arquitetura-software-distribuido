#!/usr/bin/env bash
# Plays one lesson like the player: the position every PASSO seconds of video, sent at once (no real waiting).
# Sent this fast, a whole course passes the gateway limit of 300 requests per minute: curl waits the Retry-After.
# Usage: ./scripts/assistir-aula.sh <token> <matriculaId> [aulaId] [duracaoSegundos]
set -euo pipefail
TOKEN="${1:?token}"; MATRICULA="${2:?matriculaId}"
AULA="${3:-aula-01}"; DURACAO="${4:-800}"; PASSO="${PASSO:-15}"
GATEWAY="${GATEWAY:-http://localhost:8080}"
for ((posicao = PASSO; posicao <= DURACAO; posicao += PASSO)); do
  curl -sf --retry 5 -o /dev/null -X PUT "$GATEWAY/api/v1/progresso" -H "Authorization: Bearer $TOKEN" \
    -H "Content-Type: application/json" \
    -d "{\"matriculaId\":\"$MATRICULA\",\"aulaId\":\"$AULA\",\"posicaoSegundos\":$posicao}"
done
curl -sf --retry 5 -X PUT "$GATEWAY/api/v1/progresso" -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d "{\"matriculaId\":\"$MATRICULA\",\"aulaId\":\"$AULA\",\"posicaoSegundos\":$DURACAO}"
echo

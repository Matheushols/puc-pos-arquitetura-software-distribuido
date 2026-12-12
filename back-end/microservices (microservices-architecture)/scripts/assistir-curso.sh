#!/usr/bin/env bash
# Plays every lesson of the course of the enrollment, in order. The last one concludes the course (RN08), which
# issues the certificate and sends the e-mail. PASSO=30 halves the number of requests and still counts as watched.
# Usage: ./scripts/assistir-curso.sh <token> <matriculaId> [cursoId]
set -euo pipefail
TOKEN="${1:?token}"; MATRICULA="${2:?matriculaId}"; CURSO="${3:-docker-do-zero}"
GATEWAY="${GATEWAY:-http://localhost:8080}"
DIR="$(dirname "$0")"
curl -sf "$GATEWAY/api/v1/cursos/$CURSO" | jq -r '.modulos[].aulas[] | "\(.id) \(.duracaoSegundos)"' |
while read -r AULA DURACAO; do
  printf '%s (%ss): ' "$AULA" "$DURACAO"
  "$DIR/assistir-aula.sh" "$TOKEN" "$MATRICULA" "$AULA" "$DURACAO" | jq -c '{concluida, percentual}'
done
curl -sf "$GATEWAY/api/v1/matriculas/$MATRICULA/continuar" -H "Authorization: Bearer $TOKEN" | jq '{status, percentual}'

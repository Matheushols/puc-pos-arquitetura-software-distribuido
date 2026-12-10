#!/usr/bin/env bash
# Sends the payment provider's webhook signed like the real provider would (section 17): HMAC-SHA256 of the body,
# with the SEGREDO_WEBHOOK of .env.
#
#   ./scripts/webhook.sh <reservaId> <idPagamento>              # CONFIRMADO
#   ./scripts/webhook.sh <reservaId> <idPagamento> RECUSADO
#
# PLATEIA_URL changes the entry (default http://localhost:8080).
set -euo pipefail
cd "$(dirname "$0")/.."

if [ $# -lt 2 ]; then
  sed -n '5,6p' "$0" | sed 's/^# *//'
  exit 1
fi

segredo=$(grep '^SEGREDO_WEBHOOK=' .env | cut -d= -f2-)
corpo=$(printf '{"idPagamento":"%s","reservaId":"%s","status":"%s"}' "$2" "$1" "${3:-CONFIRMADO}")
assinatura=$(printf '%s' "$corpo" | openssl dgst -sha256 -hmac "$segredo" | sed 's/^.*= //')

curl -sS -X POST "${PLATEIA_URL:-http://localhost:8080}/api/v1/pagamentos/webhook" \
  -H "Content-Type: application/json" -H "X-Assinatura: sha256=$assinatura" -d "$corpo"
echo

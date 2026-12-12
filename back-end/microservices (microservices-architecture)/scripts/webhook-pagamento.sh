#!/usr/bin/env bash
# Plays the payment gateway by hand: signs the body with PAGAMENTO_WEBHOOK_SECRET (HMAC-SHA256, section 19.2).
# Useful with PAGAMENTO_SIMULADO_AUTOMATICO=false, or to show that a repeated webhook changes nothing.
# Usage: ./scripts/webhook-pagamento.sh <idGateway> APROVADA|RECUSADA
set -euo pipefail
cd "$(dirname "$0")/.."
ID="${1:?idGateway}"; SITUACAO="${2:-APROVADA}"
SEGREDO="${PAGAMENTO_WEBHOOK_SECRET:-$(grep '^PAGAMENTO_WEBHOOK_SECRET=' .env | cut -d= -f2-)}"
CORPO="{\"idGateway\":\"$ID\",\"situacao\":\"$SITUACAO\",\"motivo\":\"\"}"
ASSINATURA="sha256=$(printf '%s' "$CORPO" | openssl dgst -sha256 -hmac "$SEGREDO" -hex | sed 's/^.* //')"
curl -s -X POST http://localhost:8080/api/v1/pagamentos/webhook -H "Content-Type: application/json" \
  -H "X-Assinatura-Pagamento: $ASSINATURA" -d "$CORPO"
echo

#!/usr/bin/env bash
# Sends a store webhook signed like a partner store would (section 18): HMAC-SHA256 over "<timestamp>.<body>".
#
#   ./scripts/webhook.sh passo-firme COMPRA_FEITA PF-88231 <usuarioId> 399.90
#   ./scripts/webhook.sh passo-firme CONFIRMADA   PF-88231
#   ./scripts/webhook.sh som-total   CANCELADA    ST-55120 "Produto devolvido"
#
# ENTRADA_URL changes the entry API (default http://localhost:8080). The secrets are the local example ones.
set -euo pipefail

if [ $# -lt 3 ]; then
  sed -n '4,6p' "$0" | sed 's/^# *//'
  exit 1
fi

loja=$1 tipo=$2 pedido=$3
case $loja in
  passo-firme) loja_id=10000000-0000-4000-8000-000000000001 segredo=${SEGREDO_PASSO_FIRME:-segredo-passo-firme-local} ;;
  som-total)   loja_id=10000000-0000-4000-8000-000000000002 segredo=${SEGREDO_SOM_TOTAL:-segredo-som-total-local} ;;
  *) echo "Loja desconhecida: $loja (use passo-firme ou som-total)" >&2; exit 1 ;;
esac

case $tipo in
  COMPRA_FEITA)
    [ $# -ge 5 ] || { echo "COMPRA_FEITA precisa de <usuarioId> <valor>" >&2; exit 1; }
    corpo=$(printf '{"tipo":"COMPRA_FEITA","pedido":"%s","usuarioId":"%s","valor":%s}' "$pedido" "$4" "$5") ;;
  CONFIRMADA)
    corpo=$(printf '{"tipo":"CONFIRMADA","pedido":"%s"}' "$pedido") ;;
  CANCELADA)
    corpo=$(printf '{"tipo":"CANCELADA","pedido":"%s","motivo":"%s"}' "$pedido" "${4:-Cancelada pela loja}") ;;
  *) echo "Tipo desconhecido: $tipo (use COMPRA_FEITA, CONFIRMADA ou CANCELADA)" >&2; exit 1 ;;
esac

timestamp=$(date +%s)
assinatura=$(printf '%s.%s' "$timestamp" "$corpo" | openssl dgst -sha256 -hmac "$segredo" | sed 's/^.*= //')

curl -sS -X POST "${ENTRADA_URL:-http://localhost:8080}/api/v1/lojas/$loja_id/webhook" \
  -H "Content-Type: application/json" \
  -H "X-Volta-Timestamp: $timestamp" \
  -H "X-Volta-Assinatura: sha256=$assinatura" \
  -d "$corpo"
echo

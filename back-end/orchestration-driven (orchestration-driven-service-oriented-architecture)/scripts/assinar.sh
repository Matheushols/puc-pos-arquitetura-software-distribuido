#!/usr/bin/env sh
# Plays the signature provider: sends the signed "ASSINADO" callback for a request, through the entry API.
# Usage: ./scripts/assinar.sh <pedidoId>   (reads SEGREDO_CALLBACK from .env)
set -eu

pedido="${1:?informe o pedidoId}"
raiz="$(cd "$(dirname "$0")/.." && pwd)"
segredo="${SEGREDO_CALLBACK:-$(grep '^SEGREDO_CALLBACK=' "$raiz/.env" | cut -d= -f2-)}"
entrada="${AVAL_ENTRADA:-http://localhost:8080}"

corpo="{\"envelopeId\":\"env-${pedido}\",\"status\":\"ASSINADO\"}"
assinatura="$(printf '%s' "$corpo" | openssl dgst -sha256 -hmac "$segredo" | sed 's/^.*= //')"

curl -sS -o /dev/null -w "callback: HTTP %{http_code}\n" -X POST "$entrada/api/v1/assinaturas/callback" \
  -H "Content-Type: application/json" -H "X-Assinatura: sha256=${assinatura}" -d "$corpo"

#!/usr/bin/env bash
# Simulates the boleto provider: the unit's boleto of a month paid on a day (section 19.6, step 5).
#
#   ./scripts/pagar-boleto.sh <unidade> <competencia AAAA-MM> <pago em AAAA-MM-DD> <valor, ex. 748.98>
set -euo pipefail
[ $# -eq 4 ] || { sed -n '4p' "$0" | sed 's/^# *//'; exit 1; }
. "$(dirname "$0")/comum.sh"

id=$(unidade "$1")
[ -n "$id" ] || { echo "unidade $1 não encontrada" >&2; exit 1; }
nosso_numero=$(api sindico GET "/api/v1/unidades/$id/cobrancas" | tr '{' '\n' \
  | grep "\"competencia\":\"$2\"" | campo nossoNumero)
[ -n "$nosso_numero" ] || { echo "a unidade $1 não tem boleto de $2: emita as cobranças antes" >&2; exit 1; }

centavos=$(printf '%s' "$4" | awk '{ printf "%d", $1 * 100 + 0.5 }')
corpo=$(printf '{"evento":"boleto.pago","nosso_numero":"%s","pago_em":"%s","valor_centavos":%s}' \
  "$nosso_numero" "$3" "$centavos")
echo "boleto $nosso_numero da unidade $1 ($2) pago em $3, R\$ $4:"
webhook /webhooks/boletos "$corpo"

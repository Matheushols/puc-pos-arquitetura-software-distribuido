#!/usr/bin/env bash
# Simulates the payment provider: a charge paid on a day, with the amount in reais (section 22.7, step 8).
#
#   ./scripts/pagar.sh <cobrancaId> <AAAA-MM-DD> <valor, ex. 3226.40>
set -euo pipefail
[ $# -eq 3 ] || { sed -n '4p' "$0" | sed 's/^# *//'; exit 1; }
. "$(dirname "$0")/comum.sh"

centavos=$(printf '%s' "$3" | awk '{ printf "%d", $1 * 100 + 0.5 }')
corpo=$(printf '{"event":"charge.paid","charge_id":"%s","paid_at":"%s","amount_cents":%s}' "$1" "$2" "$centavos")
echo "pagamento de $3 em $2: HTTP $(webhook /webhooks/pagamento "$corpo")"

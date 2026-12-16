#!/usr/bin/env bash
# Section 17.4: Viaje Minas and Rota Turismo ask for the last suite of the holiday at the same time.
# Exactly one gets 201; the other gets 409 with the alternatives. Run on a fresh database.
#
#   ./scripts/disputa-ultima-suite.sh
set -euo pipefail
cd "$(dirname "$0")"
. ./comum.sh

saida=$(mktemp -d)
trap 'rm -rf "$saida"' EXIT

for consumidor in viaje-minas rota-turismo; do
  api "$consumidor" POST /v1/reservas "$(cat exemplos/reserva-suite-feriado.json)" \
    -H "Idempotency-Key: $(uuid)" -o "$saida/$consumidor.json" -w "%{http_code}" > "$saida/$consumidor.status" &
done
wait

for consumidor in viaje-minas rota-turismo; do
  printf '%-12s %s  ' "$consumidor" "$(cat "$saida/$consumidor.status")"
  if grep -q '"codigo"' "$saida/$consumidor.json"; then
    echo "reserva $(campo codigo < "$saida/$consumidor.json"), total $(campo total < "$saida/$consumidor.json")"
  else
    echo "$(campo title < "$saida/$consumidor.json")"
  fi
done
for arquivo in "$saida"/*.status; do cat "$arquivo"; echo; done | sort | paste -sd " " -

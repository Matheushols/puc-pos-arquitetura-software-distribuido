#!/usr/bin/env bash
# Simulates the signature provider: both parties sign the contract (section 22.7, step 4).
#
#   ./scripts/assinar.sh <contratoId>
set -euo pipefail
[ $# -eq 1 ] || { sed -n '4p' "$0" | sed 's/^# *//'; exit 1; }
. "$(dirname "$0")/comum.sh"

for papel in locador locatario; do
  corpo=$(printf '{"event":"signer.completed","envelope_id":"env-roteiro","reference":"%s","signer":{"role":"%s"}}' \
    "$1" "$papel")
  echo "$papel assinou: HTTP $(webhook /webhooks/assinatura "$corpo")"
done

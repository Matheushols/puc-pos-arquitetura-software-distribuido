#!/usr/bin/env bash
# Section 13.5: sends contratos/pacts to the local Pact Broker, at http://localhost:9292.
#   ./mvnw verify && ./scripts/publicar-contratos.sh
set -euo pipefail
cd "$(dirname "$0")/.."

docker compose --profile contratos up -d --wait pact-db pact-broker
set -a; . ./.env; set +a
versao=$(git rev-parse --short HEAD)
for pacto in contratos/pacts/*.json; do
  consumidor=$(grep -A1 '"consumer"' "$pacto" | sed -n 's/.*"name": "\(.*\)".*/\1/p')
  provedor=$(grep -A1 '"provider"' "$pacto" | sed -n 's/.*"name": "\(.*\)".*/\1/p')
  curl -fsS -o /dev/null -u "$PACT_BROKER_USER:$PACT_BROKER_PASSWORD" -X PUT -H 'Content-Type: application/json' \
    --data-binary "@$pacto" "http://localhost:9292/pacts/provider/$provedor/consumer/$consumidor/version/$versao"
  echo "$consumidor -> $provedor"
done

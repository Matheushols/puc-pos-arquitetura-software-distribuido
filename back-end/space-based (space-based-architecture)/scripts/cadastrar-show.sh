#!/usr/bin/env bash
# Registers the example show of section 15 with the opening N seconds from now (default 60), so the waiting room
# can be tried without waiting for 12/12/2026.
#
#   ./scripts/cadastrar-show.sh          # opens in 1 minute
#   ./scripts/cadastrar-show.sh 0        # already open
#
# PLATEIA_URL changes the entry (default http://localhost:8080). The producer key comes from .env.
set -euo pipefail
cd "$(dirname "$0")/.."

segundos=${1:-60}
chave=$(grep '^CHAVE_PRODUTORA=' .env | cut -d= -f2-)
abertura=$(python -c "import datetime as d; print((d.datetime.now(d.timezone.utc)+d.timedelta(seconds=$segundos)).strftime('%Y-%m-%dT%H:%M:%SZ'))")

sed "s/\"abertura\": \"[^\"]*\"/\"abertura\": \"$abertura\"/" exemplos/turne-horizonte.json \
  | curl -sS -X POST "${PLATEIA_URL:-http://localhost:8080}/api/v1/shows" \
      -H "Content-Type: application/json" -H "X-Chave-Produtora: $chave" --data-binary @-
echo

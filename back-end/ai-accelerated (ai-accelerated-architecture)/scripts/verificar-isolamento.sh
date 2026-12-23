#!/bin/sh
# A10: from inside the assistant there is no way to the internet, but the model still answers.
# Usage: scripts/verificar-isolamento.sh   (with the kit up)
set -eu

dentro() { docker compose exec -T assistente "$@"; }

if dentro wget -q -T 5 -O - http://ollama:11434/api/version >/dev/null; then
  echo "ok: o assistente alcança o Ollama"
else
  echo "FALHA: o assistente não alcança o Ollama, e o teste não prova nada"; exit 1
fi
# By address, because a missing DNS alone would not prove that there is no route.
for destino in 1.1.1.1 8.8.8.8; do
  if saida=$(dentro nc -w 5 "$destino" 443 </dev/null 2>&1); then
    echo "FALHA: o assistente alcançou $destino"; exit 1
  fi
  echo "ok: $destino inacessível (${saida:-tempo esgotado})"
done

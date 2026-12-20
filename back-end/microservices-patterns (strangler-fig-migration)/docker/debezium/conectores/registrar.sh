#!/bin/sh
# PUT creates the connector or updates it, so this can run again at any time.
set -eu
CONNECT=http://connect:8083/connectors

registrar() {
  curl -fsS -X PUT -H "Content-Type: application/json" --data "@$1" "$CONNECT/$2/config" >/dev/null
}

# A wrong password or a missing publication only shows up in the state of the task.
esperar() {
  tentativa=0
  until estado=$(curl -fsS "$CONNECT/$1/status") && [ "$(echo "$estado" | grep -o RUNNING | wc -l)" -eq 2 ]; do
    tentativa=$((tentativa + 1))
    if [ "$tentativa" -ge 30 ]; then
      echo "conector $1 não iniciou: $estado" >&2
      exit 1
    fi
    sleep 1
  done
}

for arquivo in /conectores/*.json; do
  nome=$(basename "$arquivo" .json)
  registrar "$arquivo" "$nome"
  esperar "$nome"
  echo "conector $nome rodando"
done

# Shared by the scripts: reads .env, signs webhooks and calls the API with HTTP Basic.
# CHAVE_URL changes the address of the application (default http://localhost:8080).

raiz=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
if [ -f "$raiz/.env" ]; then
  set -a
  # shellcheck disable=SC1091
  . "$raiz/.env"
  set +a
fi
: "${WEBHOOK_SECRET:?WEBHOOK_SECRET não definido: copie .env.exemplo para .env}"
URL=${CHAVE_URL:-http://localhost:8080}

# Sends a provider webhook: HMAC-SHA256 of the raw body, in hex, in the X-Assinatura header.
webhook() {
  local caminho=$1 corpo=$2 assinatura
  assinatura=$(printf '%s' "$corpo" | openssl dgst -sha256 -hmac "$WEBHOOK_SECRET" | sed 's/^.*= //')
  printf '%s' "$corpo" | curl -sS -o /dev/null -w "%{http_code}" -X POST "$URL$caminho" \
    -H "Content-Type: application/json" -H "X-Assinatura: $assinatura" --data-binary @-
}

# api <login> <METHOD> <path> [json body]. Bodies go through stdin: on Windows, arguments passed to curl.exe are
# re-encoded and accented letters would no longer be UTF-8.
api() {
  local login=$1 metodo=$2 caminho=$3 corpo=${4:-}
  if [ -n "$corpo" ]; then
    printf '%s' "$corpo" | curl -sS -u "$login:${SENHA_INICIAL:?}" -X "$metodo" "$URL$caminho" \
      -H "Content-Type: application/json" --data-binary @-
  else
    curl -sS -u "$login:${SENHA_INICIAL:?}" -X "$metodo" "$URL$caminho"
  fi
}

# campo <name> < json: the first value of a field, quoted or not (enough for these responses, no jq needed).
campo() {
  grep -o "\"$1\":\"\{0,1\}[^\",}]*" | head -1 | sed "s/^\"$1\":\"\{0,1\}//"
}

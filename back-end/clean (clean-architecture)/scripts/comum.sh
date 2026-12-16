# Shared by the scripts: reads .env, signs webhooks and calls the API with bearer tokens.
# BLOCO_URL changes the address of the application (default http://localhost:8080).

raiz=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
if [ -f "$raiz/.env" ]; then
  set -a
  # shellcheck disable=SC1091
  . "$raiz/.env"
  set +a
fi
: "${WEBHOOK_SECRET:?WEBHOOK_SECRET não definido: copie .env.exemplo para .env}"
: "${BLOCO_TOKEN_SINDICO:?BLOCO_TOKEN_SINDICO não definido: copie .env.exemplo para .env}"
URL=${BLOCO_URL:-http://localhost:8080}

# token <sindico | unit>: the bearer token of the síndico or of the condômino of a unit.
token() {
  if [ "$1" = sindico ]; then printf '%s' "$BLOCO_TOKEN_SINDICO"
  else printf '%s-%s' "${BLOCO_TOKEN_CONDOMINOS:?BLOCO_TOKEN_CONDOMINOS não definido}" "$1"; fi
}

# api <sindico | unit> <METHOD> <path> [json body]. Bodies go through stdin: on Windows, arguments passed to
# curl.exe are re-encoded and accented letters would no longer be UTF-8.
api() {
  local quem=$1 metodo=$2 caminho=$3 corpo=${4:-}
  if [ -n "$corpo" ]; then
    printf '%s' "$corpo" | curl -sS -H "Authorization: Bearer $(token "$quem")" -X "$metodo" "$URL$caminho" \
      -H "Content-Type: application/json" --data-binary @-
  else
    curl -sS -H "Authorization: Bearer $(token "$quem")" -X "$metodo" "$URL$caminho"
  fi
}

# Sends a provider webhook: HMAC-SHA256 of the raw body, in hex, in the X-Assinatura header.
webhook() {
  local caminho=$1 corpo=$2 assinatura
  assinatura=$(printf '%s' "$corpo" | openssl dgst -sha256 -hmac "$WEBHOOK_SECRET" | sed 's/^.*= //')
  printf '%s' "$corpo" | curl -sS -w "\nHTTP %{http_code}\n" -X POST "$URL$caminho" \
    -H "Content-Type: application/json" -H "X-Assinatura: $assinatura" --data-binary @-
}

# unidade <identificacao>: the id of a unit of the Ipê Amarelo, as the API lists it.
unidade() {
  api sindico GET /api/v1/condominios/ipe/unidades | tr '{' '\n' \
    | grep "\"identificacao\":\"$1\"" | grep -o '"id":"[^"]*' | head -1 | sed 's/"id":"//'
}

# campo <name> < json: the first value of a field, quoted or not (enough for these responses, no jq needed).
campo() {
  grep -o "\"$1\":\"\{0,1\}[^\",}]*" | head -1 | sed "s/^\"$1\":\"\{0,1\}//"
}

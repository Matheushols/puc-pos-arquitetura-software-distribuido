# Shared by the scripts: reads .env and calls the API through the gateway with a consumer key.
# HOSPEDA_URL changes the address of the gateway (default http://localhost:9080).

raiz=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
if [ -f "$raiz/.env" ]; then
  set -a
  # shellcheck disable=SC1091
  . "$raiz/.env"
  set +a
fi
: "${CHAVE_VIAJE_MINAS:?CHAVE_VIAJE_MINAS não definida: copie .env.exemplo para .env}"
URL=${HOSPEDA_URL:-http://localhost:9080}
HOTEL=pousada-serra-sao-jose

# chave <consumer>: the API key of a consumer, from .env.
chave() {
  case $1 in
    viaje-minas) echo "$CHAVE_VIAJE_MINAS" ;;
    reserva-ja) echo "$CHAVE_RESERVA_JA" ;;
    rota-turismo) echo "$CHAVE_ROTA_TURISMO" ;;
    pousada-serra) echo "$CHAVE_POUSADA_SERRA" ;;
    operacao) echo "$CHAVE_OPERACAO" ;;
    *) echo "consumidor desconhecido: $1" >&2; return 1 ;;
  esac
}

# uuid: a random UUID without depending on uuidgen (missing in Git Bash).
uuid() {
  if command -v uuidgen >/dev/null 2>&1; then uuidgen; return; fi
  local h
  h=$(od -An -N16 -tx1 /dev/urandom | tr -d " \n")
  printf "%s-%s-4%s-a%s-%s\n" "${h:0:8}" "${h:8:4}" "${h:13:3}" "${h:17:3}" "${h:20:12}"
}

# api <consumer> <METHOD> <path> [json body] [extra curl args...]: prints the body. Bodies go through stdin: on
# Windows, arguments passed to curl.exe are re-encoded and accented letters would no longer be UTF-8.
api() {
  local consumidor=$1 metodo=$2 caminho=$3 corpo=${4:-}
  shift 4 2>/dev/null || shift $#
  if [ -n "$corpo" ]; then
    printf '%s' "$corpo" | curl -sS -X "$metodo" "$URL$caminho" -H "apikey: $(chave "$consumidor")" \
      -H "Content-Type: application/json" --data-binary @- "$@"
  else
    curl -sS -X "$metodo" "$URL$caminho" -H "apikey: $(chave "$consumidor")" "$@"
  fi
}

# status <curl args...>: only the HTTP status code.
status() {
  curl -sS -o /dev/null -w "%{http_code}" "$@"
}

# campo <name> < json: the first value of a field, quoted or not (enough for these responses, no jq needed).
campo() {
  grep -o "\"$1\":\"\{0,1\}[^\",}]*" | head -1 | sed "s/^\"$1\":\"\{0,1\}//"
}

confere() {
  local nome=$1 obtido=$2 esperado=$3
  if [ "$obtido" = "$esperado" ]; then echo "  ok    $nome: $obtido"; else echo "  FALHA $nome: $obtido (esperado $esperado)"; fi
}

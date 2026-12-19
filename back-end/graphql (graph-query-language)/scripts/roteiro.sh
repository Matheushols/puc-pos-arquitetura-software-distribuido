#!/usr/bin/env bash
# Section 22.8 and the example of section 18, through the gateway. Needs only bash, curl and docker.
#   docker compose up -d --build --wait && ./scripts/roteiro.sh
set -euo pipefail
cd "$(dirname "$0")/.."

GATEWAY=http://localhost:4000/graphql
KEYCLOAK=http://localhost:8180/realms/garagem/protocol/openid-connect/token
HB20=an_7Hq2
EVENTOS=$(mktemp)
OUVINTES=()
LOJA=
PRECOS_PARADO=

arrumar() {
  for pid in "${OUVINTES[@]}"; do kill "$pid" 2>/dev/null || true; done
  if [ -n "$PRECOS_PARADO" ]; then docker compose up -d --no-deps precos >/dev/null 2>&1 || true; fi
  if [ -n "$LOJA" ]; then mudar_preco 68900.00 >/dev/null || true; fi
  rm -f "$EVENTOS"
}
trap arrumar EXIT

passo() { printf '\n== %s\n' "$1"; }
falhar() { printf '   FALHOU: %s\n' "$1"; exit 1; }

# conferir <description> <expected text> <response>
conferir() {
  case "$3" in
    *"$2"*) printf '   ok: %s\n' "$1" ;;
    *) printf '   esperado: %s\n   recebido: %.600s\n' "$2" "$3"; falhar "$1" ;;
  esac
}

# pedir <query, with single quotes in place of double ones> [token]
pedir() {
  local consulta=${1//\'/\\\"}
  curl -sS "$GATEWAY" -H 'content-type: application/json' ${2:+-H "authorization: Bearer $2"} \
    -d "{\"query\":\"${consulta//$'\n'/ }\"}"
}

entrar() {
  curl -sS "$KEYCLOAK" -d grant_type=password -d "client_id=$2" -d "username=$1" -d "password=$1" |
    sed -E 's/.*"access_token":"([^"]+)".*/\1/'
}

ouvir() {
  curl -sSN "$GATEWAY" -H 'content-type: application/json' -H 'accept: text/event-stream' \
    -H "authorization: Bearer $2" -d "{\"query\":\"$1\"}" >>"$EVENTOS" 2>/dev/null &
  OUVINTES+=($!)
}

esperar_evento() {
  for _ in $(seq 30); do
    if grep -q "$2" "$EVENTOS"; then printf '   ok: %s\n' "$1"; return; fi
    sleep 0.1
  done
  falhar "$1"
}

mudar_preco() {
  pedir "mutation { alterarPreco(input: { anuncioId: '$HB20', novoPreco: '$1' }) { anuncio { preco } erros { codigo } } }" "$LOJA"
}
propor() {
  pedir "mutation { enviarProposta(input: { anuncioId: '$HB20', valor: '$1' }) {
    proposta { id status } erros { codigo campo } } }" "$LARISSA"
}
responder() {
  pedir "mutation { responderProposta(input: { propostaId: '$PROPOSTA', $1 }) {
    proposta { status valorContraproposta } erros { codigo } } }" "$2"
}

passo '1. Busca pública, sem login'
BUSCA=$(pedir "{ anuncios(filtro: { cidade: 'Belo Horizonte', precoMaximo: '70000.00' }, first: 3) {
  edges { node { titulo preco precoReferencia { abaixoDaFipe } vendedor { nome } } } } }")
conferir 'anúncios com vendedor e selo, de três subgrafos' '"abaixoDaFipe":' "$BUSCA"
conferir 'custo calculado nas extensões' '"estimado":' "$BUSCA"
docker compose logs --since 1m --no-log-prefix anuncios vendedores | grep -o 'consultas SQL=[0-9]*' | tail -2 | sed 's/^/   /' || true

passo '2. Telefone sem login'
VISITANTE=$(pedir "{ anuncio(id: '$HB20') { titulo vendedor { telefone } } }")
conferir 'o campo vem nulo' '"telefone":null' "$VISITANTE"
conferir 'com UNAUTHENTICATED, e o título aparece' 'UNAUTHENTICATED' "$VISITANTE"

passo '3. Página do anúncio com a Larissa'
LARISSA=$(entrar larissa garagem-app)
LOJA=$(entrar pampulha garagem-painel)
PAGINA=$(pedir "{ anuncio(id: '$HB20') { preco vendedor { telefone } precoReferencia { diferencaPercentual }
  simularFinanciamento(entrada: '20000.00', parcelas: 48) { valorParcela } } }" "$LARISSA")
conferir 'telefone revelado' '(31) 3555-0101' "$PAGINA"
conferir '3,23% abaixo da referência' '"diferencaPercentual":3.23' "$PAGINA"
conferir '48 parcelas de R$ 1.526,88' '"valorParcela":"1526.88"' "$PAGINA"

passo '4. Favorito e queda de preço ao vivo'
conferir 'anúncio favoritado' '"favoritado":true' \
  "$(pedir "mutation { favoritar(anuncioId: '$HB20') { anuncio { favoritado } erros { codigo } } }" "$LARISSA")"
ouvir 'subscription { precoAlterado { precoAnterior precoNovo anuncio { titulo } } }' "$LARISSA"
ouvir 'subscription { propostaRecebida { id valor status } }' "$LOJA"
sleep 2 # SSE does not confirm the subscription
conferir 'a loja baixa para R$ 66.900' '"preco":"66900.00"' "$(mudar_preco 66900.00)"
esperar_evento 'a Larissa recebe a queda em até 3 s' '"precoNovo":"66900.00"'
conferir 'a parcela cai para R$ 1.464,43' '"valorParcela":"1464.43"' \
  "$(pedir "{ anuncio(id: '$HB20') { simularFinanciamento(entrada: '20000.00', parcelas: 48) { valorParcela } } }")"

passo '5. Proposta, contraproposta e aceite'
conferir 'R$ 45.000 fica abaixo do mínimo' 'PROPOSTA_ABAIXO_DO_MINIMO' "$(propor 45000.00)"
ABERTA=$(propor 64000.00)
conferir 'R$ 64.000 abre a proposta' '"status":"ABERTA"' "$ABERTA"
PROPOSTA=$(sed -E 's/.*"proposta":\{"id":"([^"]+)".*/\1/' <<<"$ABERTA")
esperar_evento 'o painel da loja recebe na hora' "$PROPOSTA"
conferir 'contraproposta de R$ 65.500' '"valorContraproposta":"65500.00"' \
  "$(responder "acao: CONTRAPROPOR, valor: '65500.00'" "$LOJA")"
conferir 'a Larissa aceita' '"status":"ACEITA"' "$(responder 'acao: ACEITAR' "$LARISSA")"

passo '6. Consultas maliciosas'
conferir 'profundidade 12' 'MAX_DEPTH_EXCEEDED' "$(pedir '{ anuncios(first: 50) { edges { node { vendedor {
  anuncios(first: 50) { edges { node { vendedor { anuncios(first: 50) { edges { node { titulo } } } } } } } } } } } }')"
conferir 'custo 5100' 'COST_ESTIMATED_TOO_EXPENSIVE' \
  "$(pedir '{ anuncios(first: 100) { edges { node { fotos(first: 50) { url } } } } }')"

passo '7. Subgrafo Preços parado'
PRECOS_PARADO=1
docker compose stop -t 2 precos >/dev/null 2>&1
PARCIAL=$(pedir "{ anuncio(id: '$HB20') { titulo precoReferencia { valor } } }" "$LARISSA")
conferir 'o título continua' '"titulo":"Hyundai HB20' "$PARCIAL"
conferir 'a referência vem nula' '"precoReferencia":null' "$PARCIAL"
conferir 'com SUBGRAFO_INDISPONIVEL' 'SUBGRAFO_INDISPONIVEL' "$PARCIAL"
docker compose up -d --wait --no-deps precos >/dev/null 2>&1
PRECOS_PARADO=

printf '\nRoteiro completo.\n'

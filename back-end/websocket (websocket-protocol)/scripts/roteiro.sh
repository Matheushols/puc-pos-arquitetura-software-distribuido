#!/usr/bin/env bash
# Section 20.6 and the example of section 16, against the running stack. Needs only bash, curl and docker.
#   docker compose --profile carga build && docker compose up -d --wait && ./scripts/roteiro.sh
#   RAPIDO=1 skips the example, which takes two and a half minutes
set -euo pipefail
cd "$(dirname "$0")/.."

ENTRADA=http://localhost:8080
KEYCLOAK=http://localhost:8180/realms/martelo/protocol/openid-connect/token
ORIGEM=http://localhost:8080
PARADA=
CARGA=

arrumar() {
  if [ -n "$CARGA" ]; then docker rm -f "$CARGA" >/dev/null 2>&1 || true; fi
  if [ -n "$PARADA" ]; then docker start "$PARADA" >/dev/null 2>&1 || true; fi
}
trap arrumar EXIT

passo() { printf '\n== %s\n' "$1"; }

# conferir <description> <expected text> <response>
conferir() {
  case "$3" in
    *"$2"*) printf '   ok: %s\n' "$1" ;;
    *) printf '   FALHOU: %s\n   esperado: %s\n   recebido: %.600s\n' "$1" "$2" "$3"; exit 1 ;;
  esac
}

# handshake <origin> <ticket>: status line, headers and whatever arrives in the first second
handshake() {
  curl -siN --http1.1 --max-time 1 "$ENTRADA/ws?ticket=$2" -H "Origin: $1" \
    -H 'Connection: Upgrade' -H 'Upgrade: websocket' -H 'Sec-WebSocket-Version: 13' \
    -H 'Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==' -H 'Sec-WebSocket-Protocol: martelo.v1' | tr -d '\0' || true
}

passo '1. Leilão de exemplo, público e sem dados dos compradores'
conferir 'le_9a1 com o lote 14' '"numero":14' "$(curl -sS "$ENTRADA/api/leiloes/le_9a1")"

passo '2. Login da Beatriz e tíquete de conexão'
TOKEN=$(curl -sS "$KEYCLOAK" -d grant_type=password -d client_id=martelo-app -d username=beatriz -d password=beatriz |
  sed -E 's/.*"access_token":"([^"]+)".*/\1/')
TICKET=$(curl -sS -X POST "$ENTRADA/api/tiquetes-ws" -H "authorization: Bearer $TOKEN" |
  sed -E 's/.*"ticket":"([^"]+)".*/\1/')
conferir 'tíquete emitido' 'tk_' "$TICKET"

passo '3. Handshake'
conferir 'origem não permitida: 403' 'HTTP/1.1 403' "$(handshake https://site-malicioso.exemplo "$TICKET")"
PRIMEIRA=$(handshake "$ORIGEM" "$TICKET")
conferir 'a recusa não gastou o tíquete: 101' 'HTTP/1.1 101' "$PRIMEIRA"
conferir 'BEM_VINDO com a hora do servidor' '"horaServidor"' "$PRIMEIRA"
conferir 'o mesmo tíquete outra vez: fechada com 4001' 'tiquete invalido' "$(handshake "$ORIGEM" "$TICKET")"
case "$(docker compose logs --no-log-prefix haproxy)" in
  *tk_*) conferir 'tíquete fora do log' 'nenhum tíquete' 'há tíquetes no log do HAProxy' ;;
  *) printf '   ok: nenhum tíquete no log do HAProxy\n' ;;
esac

if [ -z "${RAPIDO:-}" ]; then
  passo '4. O lote 14 da seção 16, em tempo real'
  EXEMPLO=$(MODO=exemplo docker compose --profile carga run --rm simulador 2>/dev/null | tee /dev/stderr)
  conferir 'arremate, comissão e registro' 'RESULTADO OK' "$EXEMPLO"
fi

passo '5. 3.000 conexões, com uma instância desligada no meio da disputa'
CARGA=$(DURACAO_S=40 docker compose --profile carga run -d simulador 2>/dev/null | tail -1)
until docker logs "$CARGA" 2>&1 | grep -qE 'entregas ao vivo=[0-9]{5}'; do
  if [ "$(docker inspect -f '{{.State.Running}}' "$CARGA")" != true ]; then
    conferir 'simulador em execução' 'entregas' "$(docker logs "$CARGA" 2>&1)"
  fi
  sleep 1
done
PARADA=$(docker compose ps -q martelo | sed -n 2p)
docker stop "$PARADA" >/dev/null
printf '   instância %.12s desligada\n' "$PARADA"
docker wait "$CARGA" >/dev/null
RESUMO=$(docker logs "$CARGA" 2>&1 | tail -2)
printf '%s\n' "$RESUMO" | sed 's/^/   /'
conferir 'ninguém perdeu evento, entrega e volta no prazo' 'RESULTADO OK' "$RESUMO"
conferir 'os clientes saíram com 1001' '1001=' "$RESUMO"
docker start "$PARADA" >/dev/null
PARADA=

passo '6. Conexões novas demais do mesmo IP'
ULTIMO=
for _ in $(seq 12); do ULTIMO=$(curl -s -o /dev/null -w '%{http_code}' "$ENTRADA/api/leiloes"); done
conferir 'mais de 10 em 10 s: 429' 429 "$ULTIMO"

printf '\nTudo certo.\n'

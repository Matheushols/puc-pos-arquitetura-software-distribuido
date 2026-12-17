#!/usr/bin/env bash
# Test script of section 20.8, run against the stack started with:
#   docker compose --profile simulador up -d --build
# grpcurl runs in a container inside the compose network, with the test certificates of the certs volume.
# Reflection is off outside development, so grpcurl reads the .proto files of the repository.
set -euo pipefail
export MSYS_NO_PATHCONV=1                        # Git Bash on Windows: keep container paths as they are

cd "$(dirname "$0")/.."
SEM_SINAL_S="${SEM_SINAL_S:-60}"                 # the spec uses 720 (12 min in the mountain range)
TOKEN_OPERADOR="${TOKEN_OPERADOR:-token-paula}"

grpc() {                                          # $1 = certificate (without .crt), then grpcurl arguments
  local certificado="$1"; shift
  docker run --rm --network rota-viva_interna --user 10001 \
    -v rota-viva_certs:/certs:ro -v "$PWD/proto:/proto:ro" fullstorydev/grpcurl:v1.9.3 \
    -cacert /certs/ca.crt -cert "/certs/$certificado.crt" -key "/certs/$certificado.key" \
    -import-path /proto -proto rotaviva/telemetria/v1/telemetria.proto \
    -proto rotaviva/monitoramento/v1/cercas.proto -proto rotaviva/monitoramento/v1/alertas.proto \
    -proto rotaviva/central/v1/central.proto "$@"
}

passo() { printf '\n== %s\n' "$*"; }

passo "1. servicos de pe"
docker compose ps --format 'table {{.Service}}\t{{.Status}}'

passo "2. servicos expostos (pelos .proto: reflexao desligada fora do desenvolvimento)"
grpc rastreadores/1042 envoy:8443 list

passo "3. consulta unaria: o rastreador do 1042 consulta o proprio veiculo"
grpc rastreadores/1042 -d '{"veiculo_id": 1042}' envoy:8443 rotaviva.telemetria.v1.Telemetria/ConsultarVeiculo

passo "4. streaming do servidor: o 1042 ao vivo por 25 s (termina com DeadlineExceeded do -max-time)"
grpc rastreadores/1042 -max-time 25 -d '{"veiculo_id": 1042}' envoy:8443 \
  rotaviva.telemetria.v1.Telemetria/AcompanharVeiculo || true

passo "5. serra sem sinal: ${SEM_SINAL_S} s sem rede, depois o buffer inteiro numa chamada so"
docker compose exec -T simulador /app/sem-sinal.sh 1042 "$SEM_SINAL_S"
sleep $((SEM_SINAL_S + 25))
docker compose logs simulador | grep 'ResumoEnvio veiculo=1042' | tail -n 2 || true

passo "6. metodo interno bloqueado na borda (espera PermissionDenied)"
grpc rastreadores/1042 -d '{}' envoy:8443 rotaviva.telemetria.v1.Telemetria/AcompanharFrota || true

passo "6b. T21: o mesmo metodo pedido por gRPC-Web, como o painel no navegador (espera 403)"
docker run --rm --network rota-viva_interna --user 10001 -v rota-viva_certs:/certs:ro curlimages/curl:8.11.1 \
  -s -o /dev/null -w 'HTTP %{http_code}\n' --cacert /certs/ca.crt \
  --cert /certs/painel-central.crt --key /certs/painel-central.key \
  -H 'content-type: application/grpc-web+proto' -H 'x-grpc-web: 1' -H 'origin: https://painel.rotaviva' \
  --data-binary '' https://envoy:8443/rotaviva.telemetria.v1.Telemetria/AcompanharFrota

passo "7. desvio de rota do 1042: alerta no painel da Paula na terceira posicao fora (50 s)"
docker compose exec -T simulador /app/desviar.sh 1042 300
grpc painel-central -max-time 50 -H "authorization: Bearer $TOKEN_OPERADOR" \
  -d '{"veiculo_id": 1042, "incluir_abertos": true}' envoy:8443 \
  rotaviva.monitoramento.v1.Alertas/AcompanharAlertas || true

passo "8. ordem pelo canal bidirecional: o app do Sergio confirma sozinho"
grpc painel-central -H "authorization: Bearer $TOKEN_OPERADOR" \
  -d '{"motorista_id": 42, "tipo": "PARAR_PARA_PAUSA", "instrucao": "Pare no posto do km 112 para a pausa"}' \
  envoy:8443 rotaviva.central.v1.Central/EnviarOrdem
sleep 6
docker compose logs simulador | grep 'app: ordem' | tail -n 2 || true

passo "9. Monitoramento reiniciado no meio: retoma o fluxo da frota pelo cursor"
docker compose restart monitoramento
sleep 45
docker compose logs monitoramento | grep -i 'fluxo da frota' | tail -n 3 || true

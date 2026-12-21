#!/bin/sh
# Creates and publishes a race whose registrations open in N minutes (default 15), and writes the pre-scaling of
# Inscrições into the GitOps repository from the time Provas computes (section 10.2, T07).
. "$(dirname "$0")/comum.sh"
MINUTOS="${1:-15}"
VAGAS="${VAGAS:-12000}"

agora=$(date -u +%s)
abertura=$(date -u -d "@$((agora + MINUTOS * 60))" +%Y-%m-%dT%H:%M:00Z)
largada=$(date -u -d "@$((agora + 3 * 86400))" +%Y-%m-%dT09:00:00Z)
organizador=$(chave CHAVE_ORGANIZADOR)

prova=$(curl -sf -X POST "$ENTRADA/api/provas" -H "X-Chave: $organizador" -H 'Content-Type: application/json' -d @- <<JSON
{"nome":"Meia Maratona de Curitiba","cidade":"Curitiba","largada":"$largada","aberturaInscricoes":"$abertura",
 "vagas":$VAGAS,
 "lotes":[{"nome":"1º lote","preco":119.90,"ateQuantidade":$((VAGAS / 2))},{"nome":"2º lote","preco":149.90}],
 "pontos":[{"codigo":"LARGADA","ordem":0,"distanciaM":0},{"codigo":"KM5","ordem":1,"distanciaM":5000},
           {"codigo":"KM10","ordem":2,"distanciaM":10000},{"codigo":"KM15","ordem":3,"distanciaM":15000},
           {"codigo":"CHEGADA","ordem":4,"distanciaM":21097}],
 "categorias":[{"nome":"M18-39","peitoDe":1,"peitoAte":$VAGAS},{"nome":"F18-39","peitoDe":20001,"peitoAte":$((20000 + VAGAS))},
               {"nome":"M40+","peitoDe":40001,"peitoAte":$((40000 + VAGAS))},{"nome":"F40+","peitoDe":60001,"peitoAte":$((60000 + VAGAS))}]}
JSON
)
id=$(echo "$prova" | sed -E 's/.*"id":"([^"]+)".*/\1/')
curl -sf -X POST "$ENTRADA/api/provas/$id/publicacao" -H "X-Chave: $organizador" > /dev/null
escala=$(curl -sf "$ENTRADA/api/provas/$id/pre-escala")
inicio=$(echo "$escala" | sed -E 's/.*"inicio":"([^"]+)".*/\1/')
fim=$(echo "$escala" | sed -E 's/.*"fim":"([^"]+)".*/\1/')
replicas=$(echo "$escala" | sed -E 's/.*"replicas":([0-9]+).*/\1/')

editar_no_gitea servicos/inscricoes/values.yaml \
  "s|^preEscala:.*|preEscala: { inicio: \"$inicio\", fim: \"$fim\", replicas: $replicas }|" \
  "inscricoes: pre-escala para a abertura de $abertura"
echo "Prova $id publicada. Inscricoes abrem em $abertura (pre-escala: \"$inicio\" ate \"$fim\", $replicas replicas)."

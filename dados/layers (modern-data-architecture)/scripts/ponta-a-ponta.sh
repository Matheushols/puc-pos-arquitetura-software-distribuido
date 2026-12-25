#!/usr/bin/env bash
# Section 19 with the real containers: the station that sends everything again, the forecast, the GPS in the sea and the reprocessing.
# Uses its own Compose project, ports and passwords, and removes everything at the end.
set -euo pipefail
cd "$(dirname "$0")/.."
export MSYS_NO_PATHCONV=1 COMPOSE_PROGRESS=quiet

AMBIENTE=.env.e2e
SAIDAS=$(mktemp -d)
# The clock of the services starts at 08:20 of the day of the example.
DESLOCAMENTO=$(($(date -d '2027-05-10T08:20:00-03:00' +%s) - $(date +%s)))
while IFS= read -r linha; do
  case "$linha" in
    *troque-est*) linha="${linha%%=*}=$(openssl rand -hex 16)" ;;
    CONSULTA_PORTA=*) linha=CONSULTA_PORTA=18080 ;;
    MQTT_PORTA=*) linha=MQTT_PORTA=11883 ;;
    LOTE_SEGUNDOS=*) linha=LOTE_SEGUNDOS=2 ;;
    RELOGIO_DESLOCAMENTO=*) linha=RELOGIO_DESLOCAMENTO=$DESLOCAMENTO ;;
  esac
  echo "$linha"
done < .env.exemplo > "$AMBIENTE"
# Without the schedule: this script decides when the transformations run.
echo "AGENDA=/dev/null" >> "$AMBIENTE"

compose() { docker compose -p pedal-e2e --env-file "$AMBIENTE" --profile simulador "$@"; }
simulador() { compose run --rm --no-deps -T simulador "$@" 2>&1; }
# em <time> <dbt arguments...>: runs dbt as if it were that time of May 10th
em() { local hora=$1; shift; compose exec -T -e PEDAL_AGORA="2027-05-10T$hora-03:00" transformacao dbt --no-use-colors "$@" 2>&1; }
encerrar() {
  local codigo=$?
  [ $codigo -eq 0 ] || compose logs --tail 30 mosquitto catalogo armazenamento ingestao transformacao consulta || true
  # After the logs, so that it is the last thing on the screen.
  cat "$SAIDAS/falha" 2>/dev/null || true
  compose down -v >/dev/null 2>&1 || true
  rm -rf "$AMBIENTE" "$SAIDAS"
  exit $codigo
}
trap encerrar EXIT

falhar() { printf 'FALHOU: %s\n%s\n' "$1" "$2" > "$SAIDAS/falha"; exit 1; }
# conferir <what> <expected text> <actual output>
conferir() { case "$3" in *"$2"*) echo "ok  $1" ;; *) falhar "$1 (esperava: $2)" "$3" ;; esac; }
api() { curl -sS "localhost:18080$1"; }
# sql <query>: reads the lakehouse in the transformation container, as an analyst would
sql() {
  compose exec -T transformacao python - "$1" <<'PY' 2>&1
import os, sys
import duckdb

v = os.environ
c = duckdb.connect(config={"extension_directory": v["DUCKDB_EXTENSOES"], "memory_limit": "100MB"})
c.execute("LOAD ducklake; LOAD httpfs; LOAD postgres; SET TimeZone = 'America/Recife'")
c.execute(f"CREATE SECRET (TYPE s3, KEY_ID '{v['S3_CHAVE']}', SECRET '{v['S3_SEGREDO']}', ENDPOINT '{v['S3_ENDPOINT']}', URL_STYLE 'path', USE_SSL false)")
c.execute(f"ATTACH 'ducklake:{v['LAGO_CATALOGO']}' AS lago (DATA_PATH '{v['LAGO_DADOS']}', READ_ONLY)")
c.execute("USE lago")
for linha in c.execute(sys.argv[1]).fetchall():
    print("|".join(str(valor) for valor in linha))
PY
}
# esperar_bronze <total>: the microbatches are written every 2 seconds
esperar_bronze() {
  local total=
  for _ in $(seq 20); do
    total=$(sql "SELECT count(*) FROM bronze.eventos_brutos")
    [ "$total" = "$1" ] && return
    sleep 1
  done
  falhar "bronze com $1 eventos" "$total"
}

compose build -q
compose up -d --wait mosquitto catalogo armazenamento ingestao transformacao consulta
conferir "antes da primeira transformação" "ainda não foi calculada" "$(api /previsoes)"

# The seed runs when the container starts.
until compose logs transformacao | grep -q "Completed successfully"; do sleep 1; done
sleep 3
memoria=$(docker stats --no-stream --format '{{.MemUsage}}' $(compose ps -q) | awk '{ v=$1; if (v ~ /GiB/) f=1024; else if (v ~ /MiB/) f=1; else f=0; sub(/[A-Za-z]+/, "", v); t+=v*f } END { print int(t) }')
[ "$memoria" -lt 1024 ] || falhar "T16 memória" "$memoria MB"
echo "ok  T16 ambiente parado com $memoria MB (menos de 1 GB)"

# 19.1 and T12: the ingestion dies with messages that are not in the bronze layer yet, and the broker sends them again.
historico=$(simulador exemplo historico)
conferir "histórico publicado" "eventos publicados" "$historico"
publicados=$(echo "$historico" | grep -o '[0-9]* eventos publicados' | cut -d' ' -f1)
esperar_bronze "$publicados"
compose kill -s KILL ingestao
conferir "Marco Zero volta da falha" "3200 na volta, 1140 deles repetidos" "$(simulador reenviar --estacao marco-zero --eventos 3200 --repetidos 1140 --ate 2027-05-10T07:40:00-03:00)"
compose up -d --wait ingestao
esperar_bronze $((publicados + 4340))
echo "ok  nada se perdeu com a ingestão parada"

# The old rule was in use. The history arrived late, so it needs the nightly run (RN03).
em 07:45:00 build --select tag:noturno --vars '{"atrasados": true, "regra_abandono": 1}' > "$SAIDAS/noturno" || falhar "transformação noturna" "$(cat "$SAIDAS/noturno")"
conferir "T02 2.060 novos e 1.140 repetidos" "3200" "$(sql "SELECT count(*) FROM prata.estado_estacoes")"

simulador exemplo manha >/dev/null
esperar_bronze $((publicados + 4340 + 48))
em 08:40:00 build --select tag:operacional --vars '{"regra_abandono": 1}' > "$SAIDAS/manha" || falhar "transformação operacional" "$(cat "$SAIDAS/manha")"
gps=$(sql "SELECT strftime(instante, '%H:%M:%S'), motivo_invalido, round(velocidade_kmh / 10) FROM prata.pontos_gps WHERE viagem_id = 'marco-zero-boa-vista' AND NOT valido")
conferir "T04 o ponto no mar é inválido" "08:12:30|velocidade implausível|32.0" "$gps"
conferir "T05 distância só com os pontos válidos" "2.7" "$(sql "SELECT round(distancia_km, 1) FROM prata.viagens WHERE viagem_id = 'marco-zero-boa-vista'")"
conferir "19.1 aviso de duplicados" '"sinal":"duplicados","alvo":"marco-zero","situacao":"aviso"' "$(api /observabilidade)"

# 19.2: the forecast of 07:50
em 07:50:00 build --select previsao_saldo_estacao > "$SAIDAS/previsao" || falhar "previsão" "$(cat "$SAIDAS/previsao")"
previsao=$(api /estacoes/marco-zero/previsao)
for texto in '"bicicletasAgora":9' '"retiradasPorMinuto":0.62' '"devolucoesPorMinuto":0.26' '"saldoPorMinuto":-0.36' '"minutosAteVazia":25' 'T08:15:00-03:00' '"alerta":true'; do
  conferir "T10 Marco Zero: $texto" "$texto" "$previsao"
done

# 19.4: the reprocessing, with someone reading all the time
TOTAL="SELECT sum(valor) FROM ouro.cobranca_viagens %s WHERE tipo_fim = 'ABANDONADA' AND dia BETWEEN '2027-04-10' AND '2027-05-09'"
total() { sql "$(printf "$TOTAL" "$1")"; }
conferir "T07 regra antiga" "9888.00" "$(total "")"
versao=$(sql "SELECT max(snapshot_id) FROM ducklake_snapshots('lago')")
leituras() { while [ ! -e "$SAIDAS/fim" ]; do total "" >> "$SAIDAS/leituras"; done; }
leituras &
em 10:05:00 build --select prata.viagens+ --full-refresh --vars '{"desde": "2027-04-10", "ate": "2027-05-09"}' > "$SAIDAS/reprocesso" || falhar "reprocessamento" "$(cat "$SAIDAS/reprocesso")"
touch "$SAIDAS/fim"
wait
conferir "T07 regra nova" "3624.00" "$(total "")"
conferir "T09 viagem no tempo" "9888.00" "$(total "AT (VERSION => $versao)")"
[ "$(sort -u "$SAIDAS/leituras" | grep -cv -e '^9888.00$' -e '^3624.00$')" = 0 ] || falhar "T08 leitura durante o reprocessamento" "$(sort "$SAIDAS/leituras" | uniq -c)"
echo "ok  T08 $(wc -l < "$SAIDAS/leituras") leituras durante o reprocessamento, sempre com uma versão inteira"

# Night: the maintenance with the real catalog and storage
arquivos="SELECT count(*) FROM ducklake_list_files('lago', 'eventos_brutos', schema => 'bronze')"
antes=$(sql "$arquivos")
em 03:00:00 run-operation manutencao_lago > "$SAIDAS/manutencao" || falhar "manutenção" "$(cat "$SAIDAS/manutencao")"
depois=$(sql "$arquivos")
[ "$depois" -lt "$antes" ] || falhar "T15 compactação" "$antes → $depois"
echo "ok  T15 bronze de $antes para $depois arquivos"
conferir "T15 consultas iguais" "3624.00" "$(total "")"
em 06:00:00 docs generate > "$SAIDAS/docs" || falhar "documentação" "$(cat "$SAIDAS/docs")"
conferir "documentação do dbt" "<html" "$(api /docs/)"
conferir "Swagger UI" "/openapi.yaml" "$(api /swagger-ui/)"

# T13: the normal day arrives, and then the ingestion stops. The clock jumps 4 minutes, so that nobody has to wait for them.
compose up -d simulador
for _ in $(seq 20); do case "$(api /observabilidade)" in *'"sinal":"atualidade","situacao":"ok"'*) break ;; esac; sleep 1; done
conferir "atualidade em dia" '"sinal":"atualidade","situacao":"ok"' "$(api /observabilidade)"
compose stop simulador ingestao
sed -i "s/^RELOGIO_DESLOCAMENTO=.*/RELOGIO_DESLOCAMENTO=$((DESLOCAMENTO + 240))/" "$AMBIENTE"
compose up -d --wait --no-deps consulta
conferir "T13 ingestão parada por 4 minutos" "a ingestão parou" "$(api /observabilidade)"
echo "Roteiro completo."

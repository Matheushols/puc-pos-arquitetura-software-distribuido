#!/usr/bin/env bash
# Section 19 from the truck to the difference in the ERP file, with the real services, dbt and Soda.
# Uses its own Compose project, ports and passwords, and removes everything at the end.
set -euo pipefail
cd "$(dirname "$0")/.."
export MSYS_NO_PATHCONV=1 COMPOSE_PROGRESS=quiet

AMBIENTE=.env.e2e
SENHA=$(openssl rand -hex 16)
sed -e "s|troque-esta-senha|$SENHA|" -e "s|gere-com-openssl-rand-base64-32|$(openssl rand -base64 32)|" \
    -e 's|^COLETA_PORTA=.*|COLETA_PORTA=18080|' -e 's|^PAGAMENTO_PORTA=.*|PAGAMENTO_PORTA=18081|' .env.exemplo > "$AMBIENTE"

compose() { docker compose -p ordenha-e2e --env-file "$AMBIENTE" --profile tarefas "$@"; }
# --no-deps: the database is already up. dbt writes to /tmp to leave dbt/target alone.
tarefa() { compose run --rm --no-deps -T -e DBT_TARGET_PATH=/tmp/target -e DBT_LOG_PATH=/tmp/logs "$@"; }
encerrar() {
  local codigo=$?
  [ $codigo -eq 0 ] || compose logs --tail 20 coleta-api pagamento || true
  compose down -v >/dev/null 2>&1 || true
  rm -f "$AMBIENTE"
  exit $codigo
}
trap encerrar EXIT

falhar() { echo "FALHOU: $1"; echo "$2"; exit 1; }
# conferir <what> <expected text> <actual output>
conferir() { case "$3" in *"$2"*) echo "ok  $1" ;; *) falhar "$1 (esperava $2)" "$3" ;; esac; }
coletar() { curl -s -u "coletor:$SENHA" localhost:18080/coletas -d "$1"; }
# pagar <login> <method> <path> [body]
pagar() { curl -s -u "$1:$SENHA" -X "$2" "localhost:18081$3" ${4:+-d "$4"}; }
marco=/produtores/1042/pagamentos/2027-03

compose up -d --build --wait coleta-api pagamento
compose build laboratorio-importador dbt soda

conferir "T01 volume zero" '"campo":"volumeLitros"' "$(coletar '{"fazendaId":1042,"tanqueId":1,"instante":"2027-03-19T06:40:00-03:00","volumeLitros":"0","temperaturaC":"9.0"}')"
conferir "T02 tanque a 9 °C aceito, com aviso" "Colha a contraprova" "$(coletar '{"fazendaId":1042,"tanqueId":1,"instante":"2027-03-19T06:40:00-03:00","volumeLitros":"420","temperaturaC":"9.0","codigoAmostra":"A-0319"}')"
conferir "T05 código de barras repetido" '"status":409' "$(coletar '{"fazendaId":1042,"tanqueId":1,"instante":"2027-03-20T06:40:00-03:00","volumeLitros":"420","temperaturaC":"4.0","codigoAmostra":"A-0319"}')"
# February: a producer who delivered milk and has no sample at all (T14).
conferir "coleta sem amostra" '"avisos":[]' "$(coletar '{"fazendaId":1043,"tanqueId":2,"instante":"2027-02-10T07:00:00-03:00","volumeLitros":"300","temperaturaC":"4.0"}')"

tarefa carga-exemplos >/dev/null
if saida=$(tarefa laboratorio-importador coluna-a-menos.csv 2>&1); then falhar "T06 coluna a menos" "$saida"; fi
conferir "T06 coluna a menos" "nenhuma linha gravada" "$saida"
conferir "arquivo do laboratório" "3 análises importadas" "$(tarefa laboratorio-importador rbql-2027-03.csv 2>&1)"

conferir "sem dbt e Soda, não fecha" '"status":409' "$(pagar financeiro POST /fechamentos/2027-03)"
conferir "dbt: modelos e testes (T03, T04, T07)" "ERROR=0" "$(tarefa dbt 2>&1)"
if saida=$(tarefa soda 2027-02 2>&1); then falhar "T14 regra crítica" "$saida"; fi
conferir "T14 regra crítica do Soda" "REPROVADA crítica  Todo produtor ativo tem qualidade do mês" "$saida"
conferir "T14 pagamento bloqueado" '"bloqueados":1' "$(pagar financeiro POST /fechamentos/2027-02)"
conferir "Soda de março" "APROVADA  crítica  Todo produtor ativo tem qualidade do mês" "$(tarefa soda 2>&1)"

conferir "T12 planilha antiga reconstruída" "importados como versão 1" "$(compose exec -T pagamento /app importar-planilha 2027-03 planilha-2027-03.csv 2>&1)"
conferir "T12 valor antigo" '"valorBruto":"32419.80"' "$(pagar produtor-1042 GET $marco)"
conferir "fechamento mantém o que já foi enviado" '"mantidos":1' "$(pagar financeiro POST /fechamentos/2027-03)"

aberta=$(pagar produtor-1042 POST $marco/contestacoes '{"motivo":"Minha CBT sempre fica abaixo de 100."}')
conferir "Seu Geraldo contesta" '"responderAte":"2027-04-15"' "$aberta"
caso=/contestacoes/$(sed -E 's/.*"id":"([^"]+)".*/\1/' <<<"$aberta")
pagar financeiro POST "$caso/analise"
conferir "a analista vê o motivo" "temperatura do tanque 9,0 °C na coleta, acima de 7 °C" "$(pagar financeiro GET "$caso")"
conferir "contestação procedente" '"versaoResultante":2' "$(pagar financeiro POST "$caso/resposta" '{"resultado":"PROCEDENTE","resposta":"Amostra invalida substituida pela contraprova."}')"
extrato=$(pagar produtor-1042 GET $marco)
conferir "T11 valor correto" '"precoLitro":"2.52","valorBruto":"32810.40","valorAPagar":"390.60"' "$extrato"
conferir "T13 versão 1 mantida" '"versao":1,"status":"CONTESTADO","origem":"PLANILHA"' "$extrato"

pagar financeiro PUT /produtores/1042/dados-pessoais '{"cpf":"529.982.247-25","conta":{"banco":"001","agencia":"1234","numero":"98765-0"}}'
envio=$(pagar financeiro POST /fechamentos/2027-04/envio)
conferir "diferença enviada com abril" '"pagamentos":1' "$envio"
conferir "arquivo do ERP" "DIFERENCA,1042,2027-03,2,001,1234,98765-0,390.60" "$(pagar financeiro GET "/envios/$(sed -E 's/.*"id":([0-9]+).*/\1/' <<<"$envio")/arquivo")"
conferir "curador não vê a conta" '"status":403' "$(pagar curador GET /produtores/1042/conta-bancaria)"
if saida=$(tarefa --entrypoint psql carga-exemplos -c 'select conta_bancaria_cifrada from operacional.produtor' 2>&1); then falhar "T16" "$saida"; fi
conferir "T16 usuário da Captação lendo a conta" "permission denied" "$saida"
conferir "painel de qualidade" '"dimensao":"Completude","regras":3,"aprovadas":3' "$(pagar curador GET /qualidade/2027-03)"
echo "Roteiro completo."

#!/usr/bin/env bash
# Section 19 with the real containers: from the publication of the domains to the retirement of a version.
# Uses its own Compose project, port and passwords, and removes everything at the end.
set -euo pipefail
cd "$(dirname "$0")/.."
export MSYS_NO_PATHCONV=1 COMPOSE_PROGRESS=quiet

AMBIENTE=.env.e2e
SAIDAS=$(mktemp -d)
while IFS= read -r linha; do
  case "$linha" in *troque-est* | *gere-com-*) linha="${linha%%=*}=$(openssl rand -hex 16)" ;; esac
  echo "$linha"
done < .env.exemplo | sed 's|^CATALOGO_PORTA=.*|CATALOGO_PORTA=18090|' > "$AMBIENTE"

compose() { docker compose -p cuidar-e2e --env-file "$AMBIENTE" --profile tarefas "$@"; }
# --no-deps: everything is already up.
malha() { local dominio=$1; shift; compose run --rm --no-deps -T "malha-$dominio" "$@" 2>&1; }
# em <day> <domain> <command...>: runs the command on another day
em() { local dia=$1 dominio=$2; shift 2; compose run --rm --no-deps -T -e MALHA_HOJE="$dia" "malha-$dominio" "$@" 2>&1; }
encerrar() {
  local codigo=$?
  [ $codigo -eq 0 ] || compose logs --tail 20 origens armazenamento catalogo || true
  compose down -v >/dev/null 2>&1 || true
  rm -rf "$AMBIENTE" "$SAIDAS"
  exit $codigo
}
trap encerrar EXIT

falhar() { echo "FALHOU: $1"; echo "$2"; exit 1; }
# conferir <what> <expected text> <actual output>
conferir() { case "$3" in *"$2"*) echo "ok  $1" ;; *) falhar "$1 (esperava: $2)" "$3" ;; esac; }
# recusar <what> <expected text> <command...>: the command must fail with the text
recusar() {
  local nome=$1 texto=$2 saida; shift 2
  if saida=$("$@" 2>&1); then falhar "$nome (devia falhar)" "$saida"; fi
  conferir "$nome" "$texto" "$saida"
}
# junto <name> <command...>: runs in the background; the output is read with saida_de after esperar
junto() { local nome=$1; shift; ("$@" > "$SAIDAS/$nome" 2>&1 || echo "SAIU COM ERRO" >> "$SAIDAS/$nome") & }
esperar() { wait; }
saida_de() { cat "$SAIDAS/$1"; }

# conferir_grupo <name...>: waits for checks started with junto and shows their results
conferir_grupo() {
  esperar
  local nome
  for nome in "$@"; do
    saida_de "$nome"
    case "$(saida_de "$nome")" in *"SAIU COM ERRO"*) exit 1 ;; esac
  done
}

DESPESA=contas.despesa-assistencial-mensal
MARCO="WHERE plano_id = 'ESSENCIAL-ENF' AND competencia = '2027-03'"

compose build -q catalogo
compose up -d --wait origens catalogo

memoria=$(docker stats --no-stream --format '{{.MemUsage}}' $(compose ps -q origens armazenamento catalogo) | awk '{ v=$1; if (v ~ /GiB/) f=1024; else if (v ~ /MiB/) f=1; else f=0; sub(/[A-Za-z]+/, "", v); t+=v*f } END { print int(t) }')
[ "$memoria" -lt 1024 ] || falhar "T15 memória" "$memoria MB"
echo "ok  T15 ambiente parado com $memoria MB (menos de 1 GB)"

testar_politicas() { conferir "T13 políticas testadas" "testes aprovados" "$(malha contas testar-politicas)"; }
junto t13 testar_politicas
junto t02 recusar "T02 e RN06 na Prevenção" "RN06: o campo 'beneficiario_id'" malha prevencao validar cronicos-pseudonimizados --contrato exemplos/contrato-sem-pseudonimo.yaml
junto vazia recusar "nada publicado ainda" "ainda não foi publicado" malha atuaria publicar sinistralidade-por-plano

conferir_grupo t13 t02 vazia

# Two at a time: each one may use 512 MB.
junto despesa malha contas publicar despesa-assistencial-mensal
junto receita malha financeiro publicar receita-mensal
esperar
junto vidas malha beneficiarios publicar vidas-mensais
junto eventos malha contas publicar eventos-pagos
esperar
junto prestadores malha rede publicar prestadores
junto pedidos malha autorizacoes publicar pedidos
esperar
conferir "Contas publica a despesa" "PUBLICADO $DESPESA 1.3.0: 840 linhas" "$(saida_de despesa)"
conferir "Financeiro publica a receita" "PUBLICADO financeiro.receita-mensal 1.0.0: 210 linhas" "$(saida_de receita)"
conferir "Beneficiários publica as vidas" "PUBLICADO beneficiarios.vidas-mensais 1.0.0: 210 linhas" "$(saida_de vidas)"
conferir "Contas publica os eventos" "PUBLICADO contas.eventos-pagos 1.0.0: 210000 linhas" "$(saida_de eventos)"
conferir "Rede publica os prestadores" "PUBLICADO rede.prestadores 1.0.0: 2000 linhas" "$(saida_de prestadores)"
conferir "Autorizações publica os pedidos" "PUBLICADO autorizacoes.pedidos 1.0.0: 20000 linhas" "$(saida_de pedidos)"

recusar "Atuária ainda não é consumidora" "Registre com: malha consumir" malha atuaria publicar sinistralidade-por-plano
junto c1 malha atuaria consumir $DESPESA --campos plano_id,competencia,valor_pago,competencia_aberta,completude_estimada
junto c2 malha atuaria consumir financeiro.receita-mensal
junto c3 malha atuaria consumir beneficiarios.vidas-mensais
junto c4 malha regulacao consumir $DESPESA --para relatorio-ans-trimestral --campos plano_id,competencia,valor_pago
esperar
for c in c1 c2 c3; do conferir "Atuária registra o consumo ($c)" "REGISTRADO: atuaria.sinistralidade-por-plano usa" "$(saida_de $c)"; done
conferir "Regulação registra o consumo" "REGISTRADO: regulacao.relatorio-ans-trimestral usa" "$(saida_de c4)"
# With the dependencies, as a person runs it: "identidades" runs again and must keep the permissions.
junto sinistralidade compose run --rm -T malha-atuaria publicar sinistralidade-por-plano
junto cronicos malha prevencao publicar cronicos-pseudonimizados
esperar
conferir "Atuária publica a sinistralidade" "PUBLICADO atuaria.sinistralidade-por-plano 1.0.0: 210 linhas" "$(saida_de sinistralidade)"
conferir "Prevenção publica com pseudônimo" "PUBLICADO prevencao.cronicos-pseudonimizados 1.0.0" "$(saida_de cronicos)"
essencial=$(malha atuaria consultar "SELECT * FROM produto('atuaria.sinistralidade-por-plano') $MARCO")
for valor in 16137600.00 19680000.00 48000 0.8200 336.20 true 0.93; do conferir "T10 e T11 Essencial em março: $valor" "$valor" "$essencial"; done

junto t04 recusar "T04 grupo de 7 pessoas" "RN07: nenhum grupo com menos de 10 pessoas" malha prevencao publicar cronicos-pseudonimizados/exemplos/cronicos-por-plano
junto campo recusar "campo não registrado não é lido" "tipo_despesa" malha atuaria consultar "SELECT tipo_despesa FROM produto('$DESPESA')"
chave() { grep "^$1=" "$AMBIENTE" | cut -d= -f2; }
junto t12 recusar "T12 Financeiro escrevendo no bucket de Contas" "acesso negado pelo armazenamento" compose run --rm --no-deps -T \
  -e AWS_ACCESS_KEY_ID=financeiro -e AWS_SECRET_ACCESS_KEY="$(chave FINANCEIRO_S3_SEGREDO)" malha-contas publicar eventos-pagos

conferir_grupo t04 campo t12

renomeado=$(em 2027-04-20 contas compatibilidade despesa-assistencial-mensal --contrato exemplos/contrato-renomeado.yaml || true)
conferir "T06 incompatível" "campo removido: valor_pago" "$renomeado"
conferir "T06 afeta a Atuária" "- atuaria.sinistralidade-por-plano (v1)" "$renomeado"
conferir "T06 afeta a Regulação" "- regulacao.relatorio-ans-trimestral (v1)" "$renomeado"
recusar "T07 incompatível sem versão maior" "RN09: mudança incompatível exige uma versão maior (2.0.0)" em 2027-04-20 contas publicar despesa-assistencial-mensal --contrato exemplos/contrato-renomeado.yaml
v2=$(em 2027-04-20 contas publicar despesa-assistencial-mensal --contrato exemplos/v2/contrato.yaml)
conferir "v2 ao lado da v1" "s3://contas/despesa-assistencial-mensal/v2/" "$v2"
conferir "RN10 consumidores avisados" "avisado da nova versão: regulacao.relatorio-ans-trimestral" "$v2"
continua_legivel() { conferir "T08 a v1 continua legível" "16137600.00" "$(malha atuaria consultar "SELECT SUM(valor_pago) AS total FROM produto('$DESPESA') $MARCO")"; }
avisa_prazo() { conferir "aviso com o prazo" "pode ser retirada a partir de 19/06/2027" "$(malha atuaria avisos)"; }
junto t08 continua_legivel
junto prazo avisa_prazo
junto convivencia recusar "60 dias de convivência" "vai até 19/06/2027" em 2027-05-10 contas retirar despesa-assistencial-mensal v1
conferir_grupo t08 prazo convivencia

catalogo=$(curl -fsS localhost:18090)
for texto in beneficiarios.vidas-mensais rede.prestadores autorizacoes.pedidos contas.eventos-pagos $DESPESA-v2 financeiro.receita-mensal \
  atuaria.sinistralidade-por-plano prevencao.cronicos-pseudonimizados gerente.contas regulacao.relatorio-ans-trimestral 19/06/2027; do
  conferir "T14 catálogo com $texto" "$texto" "$catalogo"
done
conferir "Swagger UI" "/openapi.yaml" "$(curl -fsS localhost:18090/swagger-ui/)"
conferir "API: produto com a linhagem" '"produto":"financeiro.receita-mensal"' "$(curl -fsS localhost:18090/produtos/atuaria.sinistralidade-por-plano)"
conferir "API: compatibilidade" '"versaoMinima":"2.0.0"' "$(curl -fsS --data-binary @dominios/contas-medicas/despesa-assistencial-mensal/exemplos/contrato-renomeado.yaml localhost:18090/contratos/compatibilidade)"
echo "Roteiro completo."

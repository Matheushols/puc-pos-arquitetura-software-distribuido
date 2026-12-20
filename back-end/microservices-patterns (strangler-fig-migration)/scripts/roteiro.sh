#!/usr/bin/env bash
# The example of section 18 against the running stack, through the gateway like the app and the tablet do.
#   docker compose up -d --build && ./scripts/roteiro.sh
set -euo pipefail
cd "$(dirname "$0")/.."

GATEWAY=http://localhost:9080
JAEGER=http://localhost:16686
PERTO_DA_ALDEOTA='lat=-3.7372&lon=-38.5020'
ARTERIS=7891000100103
PROTETOR=7891000100202
SERENIL=7891000100608
VITAMINA=7891000100707
falhas=0

# ---------- helpers ----------
titulo() { printf '\n== %s\n' "$1"; }
confere() {   # confere <description> <expected> <actual>
  if [[ "$2" == "$3" ]]; then echo "  ok     $1: $3"; else echo "  FALHOU $1: esperado $2, veio $3"; falhas=$((falhas + 1)); fi
}
texto() { grep -o "\"$1\":\"[^\"]*\"" | head -1 | cut -d'"' -f4 || true; }            # first text field
numero() { grep -o "\"$1\":[0-9.]*" | head -1 | cut -d: -f2 || true; }               # first number field
chamar() { curl -sS --max-time 15 "$@"; }
status() { chamar -o /dev/null -w '%{http_code}' "$@"; }
aguardar() {  # aguardar <seconds> <expected> <command...>: prints the last value seen
  local fim=$((SECONDS + $1)) esperado=$2 valor; shift 2
  while valor=$("$@"); [[ "$valor" != "$esperado" ]] && (( SECONDS < fim )); do sleep 0.5; done
  echo "$valor"
}
entrar() { chamar -H 'Content-Type: application/json' -d "{\"usuario\":\"$1\",\"senha\":\"$1\"}" "$GATEWAY/api/login" | texto token; }
disponivel() { chamar "$GATEWAY/api/disponibilidade/$1?$PERTO_DA_ALDEOTA" | grep -o '"lojaId":12,[^}]*' | numero disponivel; }
pedir() {     # pedir <token> <card> <items> [curl options]
  local token=$1 corpo="{\"lojaId\":12,\"cartao\":\"$2\",\"itens\":[$3]}"; shift 3
  chamar -H "Authorization: Bearer $token" -H 'Content-Type: application/json' -d "$corpo" "$@" "$GATEWAY/api/app/pedidos"
}
item() { echo "{\"sku\":\"$1\",\"quantidade\":1}"; }
pedido() { chamar -H "Authorization: Bearer $JULIANA" "$GATEWAY/api/app/pedidos/$1"; }
situacao() { pedido "$1" | texto status; }
caminho() { chamar -D - -o /dev/null -H "Authorization: Bearer $1" "$GATEWAY/api/app/pedidos" | tr -d '\r' | sed -n 's/^[Xx]-[Cc]aminho: //p'; }
tablet() { local rota=$1; shift; chamar -H "Authorization: Bearer $FERNANDA" "$@" "$GATEWAY/api/lojas/12/separacoes$rota"; }
fisico_no_legado() {
  docker compose exec -T legado-db sh -c "psql -At -U \"\$POSTGRES_USER\" -d balcao_legado \
    -c \"SELECT qt_atual::int FROM estoque_loja WHERE cd_loja = 12 AND cd_ean = '$ARTERIS'\"" | tr -d '\r'
}
pbm() { docker compose exec -T pbm curl -fsS -X PUT -d "{\"state\":\"$1\"}" http://localhost:8080/__admin/scenarios/pbm/state >/dev/null; }
esquecer_descontos() {   # the eligibility is kept in PostgreSQL and Redis, and would hide the PBM being out
  docker compose exec -T servicos-db sh -c 'psql -q -U "$POSTGRES_USER" -d descontos -c "DELETE FROM elegibilidade"'
  docker compose exec -T redis sh -c 'redis-cli -a "$REDIS_PASSWORD" --no-auth-warning --scan --pattern "elegibilidade:*" |
    xargs -r redis-cli -a "$REDIS_PASSWORD" --no-auth-warning del' >/dev/null
}
tela() { chamar -H "Authorization: Bearer $JULIANA" "$GATEWAY/api/app/produtos/$ARTERIS?$PERTO_DA_ALDEOTA"; }
desconto_pendente() { tela | grep -o '"descontoPendente":[a-z]*' | cut -d: -f2; }
percentual() { tela | numero percentualDesconto; }
abertos() { docker compose exec -T descontos wget -qO- http://localhost:8080/prometheus | grep 'circuitbreaker_state{' | grep 'state="open"' | grep -o '[0-9.]*$'; }

insistir() {   # eight customers at a time, until half of the last 20 calls have failed
  for _ in $(seq 8); do tela >/dev/null & done; wait
  abertos
}

split_inicial=$(sed -n 's/.*PERCENTUAL_NOVO = \([0-9]*\).*/\1/p' docker/apisix/apisix.yaml)
restaurar() { ./scripts/migracao.sh "$split_inicial" >/dev/null; pbm Started || true; }
trap restaurar EXIT

# ---------- the example ----------
titulo "Entrada"
pbm Started
JULIANA=$(entrar juliana); RENATA=$(entrar renata); FERNANDA=$(entrar fernanda)
confere "sem token" 401 "$(status "$GATEWAY/api/app/pedidos")"
confere "PDV de teste não é exposto" 404 "$(status -X POST "$GATEWAY/pdv-teste/venda")"
confere "tablet de outra loja" 403 "$(status -H "Authorization: Bearer $FERNANDA" "$GATEWAY/api/lojas/14/separacoes")"

titulo "18.2 Busca com erro de digitação e disponibilidade"
confere "busca por 'arteiris 50'" "$ARTERIS" "$(chamar "$GATEWAY/api/busca?q=arteiris%2050" | texto sku)"
antes=$(disponivel $ARTERIS)
echo "  disponível na Aldeota: $antes"
[[ "${antes:-0}" -ge 2 ]] || { echo "As execuções anteriores venderam o Arteris da Aldeota. Recomece com: docker compose down -v && docker compose up -d"; exit 1; }

titulo "8.2 Divisão de tráfego por CPF (T20)"
./scripts/migracao.sh 0 >/dev/null
confere "0%: Juliana" legado "$(aguardar 15 legado caminho "$JULIANA")"
vitamina=$(disponivel $VITAMINA)
do_monolito=$(pedir "$JULIANA" tok_ok "$(item $VITAMINA)" | texto id)
confere "reserva do monólito soma no Estoque novo (T19)" $((vitamina - 1)) "$(aguardar 15 $((vitamina - 1)) disponivel $VITAMINA)"
./scripts/migracao.sh 10 >/dev/null; sleep 3
for cliente in JULIANA RENATA; do
  lados=$(for _ in 1 2 3 4 5; do caminho "${!cliente}"; done | sort -u)
  confere "10%: $cliente sempre do mesmo lado" 1 "$(wc -l <<<"$lados" | tr -d ' ')"
done
./scripts/migracao.sh 100 >/dev/null
confere "100%: Juliana" novo "$(aguardar 15 novo caminho "$JULIANA")"
confere "pedido antigo segue no monólito" 200 "$(status -H "Authorization: Bearer $JULIANA" "$GATEWAY/api/app/pedidos/$do_monolito")"

titulo "18.5 Venda no balcão chega pelo CDC"
vitamina=$(disponivel $VITAMINA)
docker compose exec -T monolito wget -qO- --header='Content-Type: application/json' \
  --post-data="{\"loja\":12,\"sku\":\"$VITAMINA\",\"qtd\":2}" http://localhost:8080/pdv-teste/venda >/dev/null
confere "disponível depois da venda de 2" $((vitamina - 2)) "$(aguardar 10 $((vitamina - 2)) disponivel $VITAMINA)"

titulo "18.3 O PBM cai e o circuito abre"
confere "desconto antes" 35 "$(aguardar 60 35 percentual)"
pbm fora
esquecer_descontos
confere "circuito aberto" 1.0 "$(aguardar 30 1.0 insistir)"

titulo "18.4 O pedido segue sem o desconto"
rastro=$(od -An -N16 -tx1 /dev/urandom | tr -d ' \n')
resposta=$(pedir "$JULIANA" tok_ok "$(item $ARTERIS),$(item $PROTETOR)" -H "traceparent: 00-$rastro-00f067aa0ba902b7-01")
id=$(texto id <<<"$resposta"); codigo=$(texto codigoRetirada <<<"$resposta")
echo "  pedido $id, código $codigo"
confere "total sem desconto" 139.8 "$(numero total <<<"$resposta")"
confere "aviso do desconto pendente" 1 "$(grep -c 'Você só paga o valor final' <<<"$resposta")"
confere "saga até a loja" CONFIRMADO "$(aguardar 30 CONFIRMADO situacao "$id")"
confere "disponível menos a reserva" $((antes - 1)) "$(aguardar 10 $((antes - 1)) disponivel $ARTERIS)"

titulo "18.6 Separação e retirada"
fisico=$(fisico_no_legado)
confere "o tablet mostra o pedido" 1 "$(tablet '' | grep -c "$id")"
tablet "/$id/pronta" -X POST >/dev/null
confere "aviso à cliente" PRONTO "$(aguardar 15 PRONTO situacao "$id")"
retirada="{\"codigo\":\"$codigo\",\"nomeNoDocumento\":\"Juliana Nogueira\",\"receitasConferidas\":[\"$ARTERIS\"]}"
confere "com o PBM fora, avisa antes (T12)" /problemas/desconto-ainda-pendente \
  "$(tablet "/$id/retirada" -H 'Content-Type: application/json' -d "$retirada" | texto type)"
pbm Started
confere "o circuito fecha com o PBM de volta" false "$(aguardar 60 false desconto_pendente)"
confere "valor no balcão (T11)" 108.34 "$(tablet "/$id/previa?receitas=$ARTERIS" | numero valor)"
confere "retirada" 204 "$(tablet "/$id/retirada" -o /dev/null -w '%{http_code}' -H 'Content-Type: application/json' -d "$retirada")"
confere "pedido" CONCLUIDO "$(aguardar 20 CONCLUIDO situacao "$id")"
confere "valor capturado" 108.34 "$(pedido "$id" | numero valorFinal)"
confere "baixa física no monólito" $((fisico - 1)) "$(aguardar 15 $((fisico - 1)) fisico_no_legado)"
confere "a baixa física fecha a conta" $((antes - 1)) "$(aguardar 10 $((antes - 1)) disponivel $ARTERIS)"

titulo "11.4 Compensações e recusas"
protetor=$(disponivel $PROTETOR)
recusado=$(pedir "$JULIANA" tok_recusado "$(item $PROTETOR)" | texto id)
confere "cartão recusado (T13)" CANCELADO "$(aguardar 20 CANCELADO situacao "$recusado")"
confere "reserva liberada" "$protetor" "$(aguardar 10 "$protetor" disponivel $PROTETOR)"
confere "controle especial (T06)" /problemas/venda-somente-no-balcao "$(pedir "$JULIANA" tok_ok "$(item $SERENIL)" | texto type)"

titulo "18.7 Um rastreamento só, do app à captura (T22)"
capturado() { grep -q '/captura' <<<"$(chamar "$JAEGER/api/traces/$rastro")" && echo sim || echo não; }
do_rastro() { chamar "$JAEGER/api/traces/$rastro" | grep -o '"serviceName":"[^"]*"' | cut -d'"' -f4 | sort -u | paste -sd' ' -; }
esperados="apisix bff-app catalogo descontos estoque lojas pagamentos pedidos"
confere "serviços no rastreamento" "$esperados" "$(aguardar 30 "$esperados" do_rastro)"
confere "a captura está nele" sim "$(aguardar 30 sim capturado)"

echo
if (( falhas > 0 )); then echo "$falhas verificações falharam"; exit 1; fi
echo "Roteiro completo. Rastreamento: $JAEGER/trace/$rastro"

#!/usr/bin/env bash
# Runs the roteiro of section 21.6 and the example of section 17 (Corpus Christi in Tiradentes) through the
# gateway, and prints each value next to the expected one.
#
#   ./scripts/roteiro.sh
#
# Run it on a fresh database (docker compose down -v; docker compose up --build): it books the last suite.
set -euo pipefail
cd "$(dirname "$0")"
. ./comum.sh

DISPONIBILIDADE="/v1/hoteis/$HOTEL/disponibilidade?chegada=2027-05-27&saida=2027-05-30&adultos=2"

relogio() {
  api operacao POST /admin/relogio "{\"agora\":\"$1\"}" >/dev/null
}

# reservar <consumer> <type> <check-in> <check-out> [key]: prints "<status> <body>".
reservar() {
  local corpo
  corpo="{\"hotelId\":\"$HOTEL\",\"tipo\":\"$2\",\"chegada\":\"$3\",\"saida\":\"$4\",\"adultos\":2,
          \"hospede\":{\"nome\":\"Hóspede de teste\",\"email\":\"hospede@exemplo.com\"}}"
  api "$1" POST /v1/reservas "$corpo" -H "Idempotency-Key: ${5:-$(uuid)}" -w " %{http_code}"
}

ultimo() { awk '{print $NF}'; }

echo "1. Documentação e vitrine pública, sem chave"
confere "GET /docs" "$(status -L "$URL/docs")" 200
confere "contrato revisado" "$(status "$URL/openapi/hospeda-v1.yaml")" 200
confere "vitrine pública" "$(status "$URL/v1/publico/hoteis/$HOTEL")" 200

echo "2. Sem chave, o gateway recusa; rotas de outro escopo também"
confere "GET /v1/hoteis sem chave" "$(status "$URL/v1/hoteis")" 401
confere "parceiro na gestão (T17)" "$(status "$URL/v1/gestao/hoteis/$HOTEL" -H "apikey: $CHAVE_VIAJE_MINAS")" 403
confere "parceiro na operação" "$(status "$URL/admin/relogio" -H "apikey: $CHAVE_VIAJE_MINAS")" 403
confere "hotel na gestão" "$(status "$URL/v1/gestao/hoteis/$HOTEL" -H "apikey: $CHAVE_POUSADA_SERRA")" 200
relogio "2027-05-10T14:00:00-03:00"

echo "3. Webhook da Viaje Minas apontado para o receptor de teste"
api viaje-minas POST /v1/webhooks \
  '{"url":"http://parceiro-webhook:8080/hooks/viaje-minas","eventos":["reserva.criada","reserva.alterada","reserva.cancelada"]}' \
  -o /dev/null
confere "URL proibida (SSRF)" "$(api viaje-minas POST /v1/webhooks \
  '{"url":"http://169.254.169.254/latest","eventos":["reserva.criada"]}' -o /dev/null -w "%{http_code}")" 422

echo "4. Disponibilidade e cache condicional (17.2)"
cabecalhos=$(mktemp)
corpo=$(api viaje-minas GET "$DISPONIBILIDADE" "" -D "$cabecalhos")
etag=$(grep -i '^etag:' "$cabecalhos" | sed 's/^[^:]*: *//; s/\r$//')
rm -f "$cabecalhos"
confere "total da suíte, 3 noites" "$(printf '%s' "$corpo" | sed 's/.*"tipo":"SUI"//' | campo total)" 2574.00
confere "suítes livres" "$(printf '%s' "$corpo" | sed 's/.*"tipo":"SUI"//' | campo livres)" 1
confere "If-None-Match" "$(status "$URL$DISPONIBILIDADE" -H "apikey: $CHAVE_VIAJE_MINAS" -H "If-None-Match: $etag")" 304

echo "5. Mínimo de noites (17.3)"
r=$(reservar rota-turismo STD 2027-05-28 2027-05-30)
confere "28 a 30/05" "$(echo "$r" | ultimo) $(echo "$r" | campo minimoNoites)" "422 3"
r=$(reservar rota-turismo STD 2027-05-26 2027-05-30)
confere "26 a 30/05" "$(echo "$r" | ultimo) $(echo "$r" | campo total)" "201 1738.00"

echo "6. A última suíte, duas agências ao mesmo tempo (17.4)"
disputa=$(./disputa-ultima-suite.sh)
echo "$disputa" | sed 's/^/     /'
confere "respostas" "$(echo "$disputa" | tail -1)" "201 409"
dono=$(echo "$disputa" | grep ' 201 ' | awk '{print $1}')
suite=$(echo "$disputa" | grep ' 201 ' | sed 's/.*reserva \([A-Z0-9-]*\).*/\1/')

echo "7. Idempotência: a mesma reserva 3 vezes (17.5)"
chave=$(uuid)
respostas=""
for i in 1 2 3; do respostas="$respostas$(reservar viaje-minas STD 2027-05-27 2027-05-30 "$chave" | ultimo) "; done
confere "três tentativas" "$respostas" "201 201 201 "
standard=$(reservar viaje-minas STD 2027-05-27 2027-05-30 "$chave")
confere "uma reserva, mesmo total" "$(echo "$standard" | campo total)" 1386.00
standard=$(echo "$standard" | campo codigo)
confere "mesma chave, outro corpo" "$(reservar viaje-minas STD 2027-05-27 2027-05-31 "$chave" | ultimo)" 422

echo "8. Alteração com ETag (17.6)"
confere "hotel muda a chegada prevista" "$(api pousada-serra PATCH "/v1/reservas/$suite" \
  '{"hospede":{"chegadaPrevista":"18:30"}}' -H 'If-Match: "v1"' -o /dev/null -w "%{http_code}")" 200
confere "parceiro com If-Match antigo" "$(api "$dono" PATCH "/v1/reservas/$suite" \
  '{"hospede":{"telefone":"+55 31 97777-0000"}}' -H 'If-Match: "v1"' -o /dev/null -w "%{http_code}")" 412
confere "parceiro relê e envia v2" "$(api "$dono" PATCH "/v1/reservas/$suite" \
  '{"hospede":{"telefone":"+55 31 97777-0000"}}' -H 'If-Match: "v2"' -o /dev/null -w "%{http_code}")" 200
outro=viaje-minas; [ "$dono" = viaje-minas ] && outro=rota-turismo
confere "outro parceiro não vê a reserva (T16)" "$(api "$outro" GET "/v1/reservas/$suite" "" -o /dev/null -w "%{http_code}")" 404

echo "9. Cancelamentos (17.7)"
relogio "2027-05-15T10:00:00-03:00"
confere "Standard em 15/05, multa" "$(api viaje-minas POST "/v1/reservas/$standard/cancelamento" '{"motivo":"cliente desistiu"}' \
  -H "Idempotency-Key: $(uuid)" | campo multa)" 0.00
relogio "2027-05-24T10:00:00-03:00"
confere "Suíte em 24/05, multa" "$(api "$dono" POST "/v1/reservas/$suite/cancelamento" '{}' \
  -H "Idempotency-Key: $(uuid)" | campo multa)" 858.00
confere "link de cancelamento some" "$(api "$dono" GET "/v1/reservas/$suite" | grep -c '"cancelamento":{"href"' || true)" 0

echo "10. Um parceiro estoura o plano (17.8)"
contagem=$(for i in $(seq 1 90); do status -H "apikey: $CHAVE_RESERVA_JA" "$URL/v1/hoteis"; echo; done | sort | uniq -c \
  | awk '{printf "%s×%s ", $1, $2}')
confere "Reserva Já, 90 em um minuto" "$contagem" "60×200 30×429 "
confere "Retry-After no 429" "$(curl -sS -o /dev/null -D - -H "apikey: $CHAVE_RESERVA_JA" "$URL/v1/hoteis" \
  | grep -ci '^retry-after:')" 1
confere "Viaje Minas não percebe nada" "$(status -H "apikey: $CHAVE_VIAJE_MINAS" "$URL/v1/hoteis")" 200

echo "11. Webhooks recebidos pelo parceiro (17.9)"
sleep "${ESPERA_WEBHOOKS:-3}"
recebidos=$(curl -sS "http://localhost:8089/__admin/requests" | grep -o '"Hospeda-Evento" *: *"[a-z.]*"' \
  | sed 's/.*"\([a-z.]*\)"$/\1/' | sort | uniq -c | awk '{printf "%s×%s ", $1, $2}')
echo "     $recebidos"
confere "algum reserva.cancelada assinado" "$(curl -sS "http://localhost:8089/__admin/requests" \
  | grep -c 'Hospeda-Assinatura' | awk '{print ($1 > 0) ? "sim" : "não"}')" sim

echo "12. Métricas por parceiro no Prometheus (pode levar até 15 s)"
for i in $(seq 1 10); do
  valor=$(curl -sS "http://localhost:9090/api/v1/query" \
    --data-urlencode 'query=sum(apisix_http_status{consumer="reserva_ja",code="429"})' \
    | grep -o '"value":\[[^]]*\]' | sed 's/.*,"\([0-9.]*\)"\]/\1/' || true)
  [ -n "$valor" ] && break
  sleep 3
done
confere "apisix_http_status{consumer=\"reserva_ja\",code=\"429\"}" "${valor:-sem dados}" 31

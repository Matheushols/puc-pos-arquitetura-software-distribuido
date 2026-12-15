#!/usr/bin/env bash
# Runs the roteiro of section 22.7 against the running Compose stack, moving the clock from January 2027 to
# July 2028, and prints the values of section 18 next to the expected ones.
#
#   ./scripts/roteiro.sh
#
# Run it on a fresh database (docker compose down -v; docker compose up --build), since it publishes a listing.
set -euo pipefail
cd "$(dirname "$0")"
. ./comum.sh

espera=${ESPERA_EVENTOS:-3}

relogio() {
  api operacao POST /admin/relogio "{\"agora\":\"$1\"}" >/dev/null
}

confere() {
  local nome=$1 obtido=$2 esperado=$3
  if [ "$obtido" = "$esperado" ]; then echo "  ok   $nome: $obtido"; else echo "  FALHA $nome: $obtido (esperado $esperado)"; fi
}

# cobranca <contratoId> <AAAA-MM>: the rent charge of a month, as one JSON object.
cobranca() {
  api carla GET "/api/v1/contratos/$1/cobrancas" | sed 's/},{/}\n{/g' | grep "\"competencia\":\"$2\"" \
    | grep '"tipo":"ALUGUEL"' | head -1
}

# pagar_competencia <contratoId> <AAAA-MM> [day paid, default the due date]
pagar_competencia() {
  local contrato=$1 mes=$2 vencimento pago id total
  vencimento=$(date -d "$mes-01 +1 month" +%Y-%m-10)
  pago=${3:-$vencimento}
  relogio "$(date -d "$vencimento -10 days" +%Y-%m-%d)T01:00:00-03:00"
  api operacao POST /admin/financeiro/cobrancas >/dev/null
  id=$(cobranca "$contrato" "$mes" | campo id)
  relogio "${pago}T12:00:00-03:00"
  total=$(api carla GET "/api/v1/cobrancas/$id/valor-devido" | campo total)
  ./pagar.sh "$id" "$pago" "$total" >/dev/null
  echo "  $mes: $total pago em $pago"
}

echo "1. Antônio publica o anúncio de 2.950,00"
relogio 2027-01-04T09:00:00-03:00
anuncio=$(api antonio POST /api/v1/anuncios '{"logradouro":"Rua Pernambuco, 1000, apto 302","bairro":"Funcionários",
  "cidade":"Belo Horizonte","quartos":2,"areaM2":68,"valorPedido":2950.00}' | campo id)
echo "  anúncio $anuncio"

echo "2. Proposta de 2.700,00, contraproposta de 2.800,00 e aceite"
proposta=$(api carla POST "/api/v1/anuncios/$anuncio/propostas" '{"valor":2700.00,"entradaDesejada":"2027-01-15"}' \
  | campo id)
relogio 2027-01-05T10:00:00-03:00
api antonio POST "/api/v1/propostas/$proposta/contrapropostas" '{"valor":2800.00}' >/dev/null
confere "proposta" "$(api carla POST "/api/v1/propostas/$proposta/aceite" | campo status)" ACEITA

echo "3. Análise da renda de 9.500,00 e escolha da caução"
api marina POST "/api/v1/propostas/$proposta/analise" \
  '{"rendas":[{"titular":"INQUILINO","cpf":"529.982.247-25","valor":9500.00}]}' >/dev/null
erro=$(api carla POST "/api/v1/propostas/$proposta/contrato" '{"garantia":{"modalidade":"CAUCAO","valor":8400.01}}' \
  | campo type)
confere "caução de 8.400,01" "${erro##*/}" caucao-acima-do-limite
contrato=$(api carla POST "/api/v1/propostas/$proposta/contrato" '{"garantia":{"modalidade":"CAUCAO","valor":5600.00}}' \
  | campo id)
echo "  contrato $contrato"

echo "4. Assinaturas em 12/01/2027 (veja no log os três módulos reagindo a ContratoAssinado)"
relogio 2027-01-12T14:00:00-03:00
./assinar.sh "$contrato"
sleep "$espera"
confere "contrato" "$(api carla GET "/api/v1/contratos/$contrato" | campo status)" VIGENTE
confere "anúncio" "$(api carla GET "/api/v1/anuncios/$anuncio" | campo status)" ALUGADO
vistoria_entrada=$(api paulo GET "/api/v1/contratos/$contrato/vistorias" | campo id)
relogio 2027-01-14T10:00:00-03:00
api paulo POST "/api/v1/vistorias/$vistoria_entrada/conclusao" '{"ambientes":[
  {"nome":"Quarto","itens":[{"nome":"parede","estado":"BOM"},{"nome":"piso","estado":"BOM"}]},
  {"nome":"Sala","itens":[{"nome":"piso","estado":"BOM"}]}]}' >/dev/null
echo "  vistoria de entrada concluída em 14/01/2027"

echo "5. Cobranças de 2027, cada uma paga no vencimento"
for mes in 2027-01 2027-02 2027-03 2027-04 2027-05 2027-06 2027-07 2027-08 2027-09 2027-10 2027-11 2027-12; do
  pagar_competencia "$contrato" "$mes"
done
confere "primeira cobrança" "$(cobranca "$contrato" 2027-01 | campo valor)" 1535.48

echo "6. Reajuste em 15/01/2028 com o IPCA do WireMock"
relogio 2028-01-15T06:00:00-03:00
api operacao POST /admin/locacao/reajustes >/dev/null
confere "aluguel vigente" "$(api carla GET "/api/v1/contratos/$contrato" | campo aluguelVigente)" 2926.00

echo "7. Segundo reajuste no mesmo dia"
erro=$(api operacao POST "/admin/locacao/contratos/$contrato/reajuste" | campo type)
confere "erro" "${erro##*/}" reajuste-antes-de-um-ano
sleep "$espera"

echo "8. Cobranças de 2028; a de março paga com 8 dias de atraso"
pagar_competencia "$contrato" 2028-01
pagar_competencia "$contrato" 2028-02
pagar_competencia "$contrato" 2028-03 2028-04-18
confere "março com encargos" "$(cobranca "$contrato" 2028-03 | campo valorPago)" 3226.40
for mes in 2028-04 2028-05; do pagar_competencia "$contrato" "$mes"; done

echo "9. Rescisão com devolução em 15/07/2028"
relogio 2028-06-10T15:00:00-03:00
multa=$(api carla GET "/api/v1/contratos/$contrato/simulacao-rescisao?devolucao=2028-07-15&motivo=OUTRO" | campo multa)
confere "multa simulada" "$multa" 3511.20
api carla POST "/api/v1/contratos/$contrato/rescisao" '{"devolucao":"2028-07-15","motivo":"OUTRO"}' >/dev/null
sleep "$espera"
pagar_competencia "$contrato" 2028-06

echo "10. Vistoria de saída com o reparo de 450,00 e acerto da caução"
relogio 2028-07-15T10:00:00-03:00
saida=$(api paulo GET "/api/v1/contratos/$contrato/vistorias" | sed 's/},{"id"/}\n{"id"/g' | grep '"tipo":"SAIDA"' \
  | campo id)
api paulo POST "/api/v1/vistorias/$saida/reparos" '{"ambiente":"Quarto","item":"parede","estado":"DANIFICADO",
  "descricao":"pintura da parede do quarto com manchas","orcamento":450.00}' >/dev/null
api paulo POST "/api/v1/vistorias/$saida/conclusao" '{"ambientes":[
  {"nome":"Quarto","itens":[{"nome":"parede","estado":"DANIFICADO","observacao":"manchas"},
                            {"nome":"piso","estado":"DESGASTE_NATURAL"}]},
  {"nome":"Sala","itens":[{"nome":"piso","estado":"BOM"}]}]}' >/dev/null
sleep "$espera"
caucao=$(api carla GET "/api/v1/contratos/$contrato/caucao")
confere "débitos" "$(printf '%s' "$caucao" | campo totalDebitos)" 5282.62
confere "devolvido a Carla" "$(printf '%s' "$caucao" | campo devolvido)" 317.38
confere "contrato" "$(api carla GET "/api/v1/contratos/$contrato" | campo status)" ENCERRADO

echo "11. Repasses ao Sr. Antônio e e-mails"
repasses=$(api antonio GET /api/v1/proprietarios/00000000-0000-0000-0000-00000000a001/repasses)
printf '%s' "$repasses" | grep -q '"liquido":2576.00' && echo "  ok   repasse de mês cheio: 2576.00" \
  || echo "  FALHA repasse de 2576.00 não encontrado"
printf '%s' "$repasses" | grep -q '"liquido":2968.29' && echo "  ok   repasse de março: 2968.29" \
  || echo "  FALHA repasse de 2968.29 não encontrado"
echo "  Abra http://localhost:8025 para ver os e-mails de reajuste, rescisão e acerto."

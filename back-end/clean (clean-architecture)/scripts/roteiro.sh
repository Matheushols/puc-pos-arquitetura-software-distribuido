#!/usr/bin/env bash
# The whole of section 19.6 in one go, with the application already up (docker compose up --build).
set -euo pipefail
cd "$(dirname "$0")/.."
. scripts/comum.sh

passo() { printf '\n== %s\n' "$1"; }

passo "1. fechar dezembro pela API"
api sindico POST /api/v1/condominios/ipe/competencias/2026-12/fechamento; echo

passo "2. fechar de novo, pela linha de comando (mesmo caso de uso)"
set +e
docker compose run --rm cli fechar-mes --condominio ipe --competencia 2026-12
echo "código de saída: $?"
set -e

passo "3. prestação de contas de dezembro"
docker compose run --rm cli prestacao-contas --condominio ipe --competencia 2026-12

passo "4. emitir as cobranças (e-mails em http://localhost:8025)"
docker compose run --rm cli emitir-cobrancas --condominio ipe --competencia 2026-12

passo "5. pagamento atrasado do 504"
./scripts/pagar-boleto.sh 504 2026-12 2027-01-20 748.98

passo "6. duas reservas para o mesmo sábado, ao mesmo tempo"
./scripts/reservas-simultaneas.sh salao 2027-01-16 302 1101

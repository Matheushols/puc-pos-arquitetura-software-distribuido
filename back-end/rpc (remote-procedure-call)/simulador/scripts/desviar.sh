#!/bin/sh
# Drives a truck 2.4 km away from its planned route for some seconds (default 5 minutes): after the third
# position outside the corridor Monitoramento raises DESVIO_DE_ROTA, and resolves it when the truck is back.
# Usage: desviar.sh <veiculo> [segundos]
set -eu
veiculo="${1:?informe o veiculo, por exemplo 1042}"
segundos="${2:-300}"
mkdir -p "${CONTROLE:-/tmp/rotaviva}"
echo $(( $(date +%s) + segundos )) > "${CONTROLE:-/tmp/rotaviva}/${veiculo}.desvio"
echo "veiculo ${veiculo} fora da rota por ${segundos} s"

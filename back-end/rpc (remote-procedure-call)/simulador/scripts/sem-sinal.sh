#!/bin/sh
# Cuts the signal of a truck for some seconds: its tracker keeps the positions in the buffer and sends
# them all when the signal is back (section 16.4). Usage: sem-sinal.sh <veiculo> <segundos>
set -eu
veiculo="${1:?informe o veiculo, por exemplo 1042}"
segundos="${2:-720}"
mkdir -p "${CONTROLE:-/tmp/rotaviva}"
echo $(( $(date +%s) + segundos )) > "${CONTROLE:-/tmp/rotaviva}/${veiculo}.sem-sinal"
echo "veiculo ${veiculo} sem sinal por ${segundos} s"

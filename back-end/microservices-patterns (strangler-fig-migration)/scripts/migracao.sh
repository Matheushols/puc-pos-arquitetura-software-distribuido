#!/usr/bin/env bash
# Section 8.2: how many percent of the customers order through the new services. APISIX reloads the file by itself.
#   ./scripts/migracao.sh 10      # week 1
#   ./scripts/migracao.sh 0       # back to the monolith
set -euo pipefail

percentual=${1:-}
if ! [[ "$percentual" =~ ^[0-9]+$ ]] || (( percentual > 100 )); then
  echo "uso: $0 <0 a 100>" >&2
  exit 2
fi

arquivo="$(dirname "$0")/../docker/apisix/apisix.yaml"
novo=$(sed "s/PERCENTUAL_NOVO = [0-9]*/PERCENTUAL_NOVO = $percentual/" "$arquivo")
# Written in place: a new file would have another inode, and the container would keep reading the old one.
printf '%s\n' "$novo" > "$arquivo"
echo "$percentual% dos clientes no caminho novo"

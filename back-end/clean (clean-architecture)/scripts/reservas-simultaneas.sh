#!/usr/bin/env bash
# Two families ask for the same area and day at the same instant (section 19.6, step 6).
#
#   ./scripts/reservas-simultaneas.sh <salao | churrasqueira> <dia AAAA-MM-DD> <unidade> <unidade>
set -euo pipefail
[ $# -eq 4 ] || { sed -n '4p' "$0" | sed 's/^# *//'; exit 1; }
. "$(dirname "$0")/comum.sh"

area=$1 dia=$2
pasta=$(mktemp -d)
trap 'rm -rf "$pasta"' EXIT

for u in "$3" "$4"; do
  id=$(unidade "$u")
  [ -n "$id" ] || { echo "unidade $u não encontrada" >&2; exit 1; }
  printf '%s' "$id" > "$pasta/$u.id"
done

# Both requests leave together, in the background.
for u in "$3" "$4"; do
  printf '{"area":"%s","dia":"%s"}' "$area" "$dia" | curl -sS -o "$pasta/$u.json" -w "%{http_code}" \
    -H "Authorization: Bearer $(token "$u")" -H "Content-Type: application/json" \
    -X POST "$URL/api/v1/unidades/$(cat "$pasta/$u.id")/reservas" --data-binary @- > "$pasta/$u.status" &
done
wait

for u in "$3" "$4"; do
  echo "unidade $u: HTTP $(cat "$pasta/$u.status")"
  echo "  $(cat "$pasta/$u.json")"
done

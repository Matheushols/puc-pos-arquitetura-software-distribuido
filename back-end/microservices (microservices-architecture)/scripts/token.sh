#!/usr/bin/env bash
# Prints an access token of a test user of the realm (trilha-cli client, password grant: development only).
# Usage: ./scripts/token.sh beatriz        (the password is TRILHA_USUARIOS_SENHA of the .env)
set -euo pipefail
cd "$(dirname "$0")/.."
USUARIO="${1:?informe o usuário: beatriz, diego, paulo ou ana}"
SENHA="${TRILHA_USUARIOS_SENHA:-$(grep '^TRILHA_USUARIOS_SENHA=' .env | cut -d= -f2-)}"
curl -sf -X POST http://localhost:8180/realms/trilha/protocol/openid-connect/token \
  -d grant_type=password -d client_id=trilha-cli -d "username=$USUARIO" --data-urlencode "password=$SENHA" \
  | jq -r .access_token

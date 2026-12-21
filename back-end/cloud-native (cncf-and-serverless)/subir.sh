#!/bin/sh
# Section 22.7: registry and Git, images, and then the cluster, which Argo CD fills from Git.
set -eu
cd "$(dirname "$0")"
[ -f .env ] || cp .env.exemplo .env
. ./.env

echo "1/3 registro e Gitea"
docker compose up -d --wait registro gitea
docker compose exec -T -u git gitea gitea admin user create --admin --must-change-password=false \
  --username "$GITEA_ADMIN" --password "$GITEA_SENHA" --email admin@largada.local 2>/dev/null \
  || echo "Usuario do Gitea ja existe."

if [ "${1:-}" != --sem-imagens ]; then
  echo "2/3 imagens"
  # The two native images use about 6 GB each while compiling, so they are built one at a time, and apart from
  # the JVM images, which share one Maven build.
  docker compose build img-numero-na-foto
  docker compose build img-certificado
  docker compose --profile imagens build $(docker compose --profile imagens config --services \
    | grep '^img-' | grep -v -e '^img-numero-na-foto$' -e '^img-certificado$')
  docker compose --profile imagens push -q
fi

echo "3/3 cluster e preparacao"
docker compose up -d --wait k3s
docker compose up --no-deps --exit-code-from preparacao preparacao
docker compose cp k3s:/saida/kubeconfig.yaml ./kubeconfig.yaml

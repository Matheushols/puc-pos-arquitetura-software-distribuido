#!/bin/sh
# Shared by the scripts: the address of the entrance, the channel keys and changes to the GitOps repository.
set -eu
cd "$(dirname "$0")/.."
. ./.env
export KUBECONFIG="${KUBECONFIG:-$(pwd)/kubeconfig.yaml}"
ENTRADA="${ENTRADA:-http://localhost:8080}"

chave() {
  kubectl -n largada get secret chaves-de-canal -o "jsonpath={.data.$1}" | base64 -d
}

# A change to the cluster is a commit in Gitea; Argo CD applies it (section 9).
editar_no_gitea() {
  arquivo="$1"; expressao="$2"; mensagem="$3"
  copia="$(mktemp -d)"
  git clone -q "http://$GITEA_ADMIN:$GITEA_SENHA@localhost:3000/$GITEA_ADMIN/gitops.git" "$copia"
  sed -i "$expressao" "$copia/$arquivo"
  git -C "$copia" -c user.name=largada -c user.email=largada@largada.local commit -q -am "$mensagem"
  git -C "$copia" push -q origin HEAD
  rm -rf "$copia"
  echo "Gitea: $mensagem"
}

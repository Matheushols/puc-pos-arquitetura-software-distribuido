#!/bin/sh
# Publishes the GitOps repository, installs Argo CD and hands the cluster over to it. It can run again at any time.
set -eu
export KUBECONFIG=/tmp/kubeconfig
sed 's#https://127.0.0.1:6443#https://k3s:6443#' /saida/kubeconfig.yaml > "$KUBECONFIG"

REPOSITORIO="http://$GITEA_ADMIN:$GITEA_SENHA@gitea:3000/$GITEA_ADMIN/gitops.git"
TRABALHO=/tmp/gitops

git config --global user.name preparacao
git config --global user.email preparacao@largada.local
git config --global init.defaultBranch main

publicar_repositorio() {
  curl -fsS -u "$GITEA_ADMIN:$GITEA_SENHA" -H 'content-type: application/json' \
    -d '{"name":"gitops","private":false}' http://gitea:3000/api/v1/user/repos >/dev/null 2>&1 || true
  git clone -q "$REPOSITORIO" "$TRABALHO" 2>/dev/null
  cd "$TRABALHO"
  if [ -d aplicacoes ] && [ "$REPUBLICAR" != sim ]; then
    echo "Repositorio GitOps ja publicado: mantido como esta no Gitea."
    return
  fi
  # The sealed secrets exist only in Gitea, because they belong to the key of this cluster.
  find . -mindepth 1 -maxdepth 1 ! -name .git ! -name plataforma -exec rm -rf {} +
  [ ! -d plataforma ] || find plataforma -mindepth 1 -maxdepth 1 ! -name segredos -exec rm -rf {} +
  cp -r /gitops/. .
  grep -rl 'gitea:3000/largada/' aplicacoes bootstrap | xargs -r sed -i "s#gitea:3000/largada/#gitea:3000/$GITEA_ADMIN/#"
  git add -A
  git diff --cached --quiet || git commit -qm "estado inicial ($MODO)"
  git push -q origin HEAD:main
}

# The pods use CoreDNS, which does not know the names of the Compose network.
ensinar_gitea_ao_coredns() {
  IP_GITEA=$(getent hosts gitea | awk '{print $1}')
  kubectl -n kube-system create configmap coredns-custom --dry-run=client -o yaml \
    --from-literal=gitea.server="gitea:53 {
  hosts {
    $IP_GITEA gitea
  }
}" | kubectl apply -f -
  kubectl -n kube-system rollout restart deploy/coredns
  kubectl -n kube-system rollout status deploy/coredns --timeout=120s
}

instalar_argocd() {
  helm upgrade --install argocd argo-cd --repo https://argoproj.github.io/argo-helm --version 7.7.11 \
    -n argocd --create-namespace -f /preparacao/argocd.yaml --wait --timeout 10m
}

# After the k3s container restarts, the pods of the ambient mesh keep running but lose the redirection to the new
# ztunnel: their connections time out. The ones that started before it are created again; on a new cluster, none.
refazer_pods_da_malha() {
  inicio=$(kubectl -n istio-system get pods -l app=ztunnel \
    -o jsonpath='{.items[0].status.containerStatuses[0].state.running.startedAt}' 2>/dev/null || true)
  [ -n "$inicio" ] || return 0
  for ns in $(kubectl get ns -l istio.io/dataplane-mode=ambient -o jsonpath='{.items[*].metadata.name}'); do
    kubectl -n "$ns" get pods -o json \
      | jq -r --arg inicio "$inicio" '.items[] | select(.status.startTime != null and .status.startTime < $inicio) | .metadata.name' \
      | xargs -r kubectl -n "$ns" delete pod --wait=false
  done
}

publicar_repositorio
until kubectl -n kube-system get deploy/coredns >/dev/null 2>&1; do sleep 2; done
ensinar_gitea_ao_coredns
instalar_argocd
kubectl apply -n argocd -f "$TRABALHO/bootstrap/raiz-${MODO}.yaml"
sh /preparacao/selar-segredos.sh "$TRABALHO"
refazer_pods_da_malha
echo "Argo CD instalado. O resto vem do Git. Acompanhe com: kubectl -n argocd get applications"

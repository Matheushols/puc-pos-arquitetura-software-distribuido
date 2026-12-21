#!/bin/sh
# Renders everything Argo CD would apply, in both modes, and checks it: Kubernetes schemas (kubeconform) and the
# policy against plain secrets (conftest, T20). Runs in the image alpine/k8s, locally and in the CI.
set -eu
cd "$(dirname "$0")/../largada-gitops"
SAIDA="${SAIDA:-$(mktemp -d)}"
KUBECONFORM=v0.6.7
CONFTEST=0.56.0

instalar() {
  command -v kubeconform > /dev/null || curl -sfL "https://github.com/yannh/kubeconform/releases/download/$KUBECONFORM/kubeconform-linux-amd64.tar.gz" | tar xz -C /usr/local/bin kubeconform
  command -v conftest > /dev/null || curl -sfL "https://github.com/open-policy-agent/conftest/releases/download/v$CONFTEST/conftest_${CONFTEST}_Linux_x86_64.tar.gz" | tar xz -C /usr/local/bin conftest
}

renderizar() {
  helm lint --quiet charts/servico-padrao -f servicos/inscricoes/values.yaml
  for modo in completo reduzido; do
    helm template aplicacoes aplicacoes --set modo="$modo" > "$SAIDA/aplicacoes-$modo.yaml"
    for valores in servicos/*/values.yaml; do
      servico=$(basename "$(dirname "$valores")")
      istio=$([ "$modo" = completo ] && echo true || echo false)
      helm template "$servico" charts/servico-padrao -f "$valores" --namespace largada \
        --set plataforma.istio="$istio" --set plataforma.rollouts="$istio" --set plataforma.opentelemetry="$istio" \
        > "$SAIDA/servico-$servico-$modo.yaml"
    done
  done
  # Every kustomization that is a leaf: a base is checked through its overlays.
  find plataforma funcoes -name kustomization.yaml | while read -r arquivo; do
    pasta=$(dirname "$arquivo")
    case "$pasta" in */base) continue ;; esac
    kustomize build "$pasta" > "$SAIDA/$(echo "$pasta" | tr / -).yaml"
  done
  cp funcoes/*.yaml bootstrap/*.yaml "$SAIDA/"
}

instalar
renderizar
echo "Manifestos em $SAIDA"
# CRDs come from the community catalog; the few it does not know are skipped, not failed.
kubeconform -summary -strict -ignore-missing-schemas -skip CustomResourceDefinition \
  -schema-location default \
  -schema-location 'https://raw.githubusercontent.com/datreeio/CRDs-catalog/main/{{.Group}}/{{.ResourceKind}}_{{.ResourceAPIVersion}}.json' \
  "$SAIDA"
conftest verify --policy ../politicas
conftest test --policy ../politicas "$SAIDA"/*.yaml

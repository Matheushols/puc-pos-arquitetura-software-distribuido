#!/bin/sh
# Creates random passwords, seals them with the public key of the controller of this cluster and commits the result.
# No password is ever written in plain text, neither in Git nor on the disk of the host.
set -eu
cd "$1"
DESTINO=plataforma/segredos
CONTROLADOR="--controller-name sealed-secrets --controller-namespace sealed-secrets"

echo "Esperando o Sealed Secrets, instalado pelo Argo CD..."
until kubectl -n sealed-secrets rollout status deploy/sealed-secrets --timeout=30s >/dev/null 2>&1; do sleep 5; done

# A cluster created again has another key, and the old secrets cannot be opened with it.
if ls $DESTINO/*.yaml >/dev/null 2>&1 \
   && kubeseal $CONTROLADOR --validate < "$DESTINO/seaweedfs-s3.dados.yaml" 2>/dev/null; then
  echo "Segredos ja selados com a chave deste cluster."
  exit 0
fi

aleatorio() { head -c 32 /dev/urandom | base64 | tr -d '+/=\n'; }

# selar <namespace> <name> <type> <key=value>...
selar() {
  ns=$1; nome=$2; tipo=$3; shift 3
  for par in "$@"; do set -- "$@" "--from-literal=$par"; shift; done
  kubectl create secret generic "$nome" -n "$ns" --type="$tipo" --dry-run=client -o yaml "$@" \
    | kubeseal $CONTROLADOR --format yaml > "$DESTINO/$nome.$ns.yaml"
}

mkdir -p $DESTINO
rm -f $DESTINO/*.yaml

# One database user per service. The operator reads it in "dados", and the service in its own namespace.
for base in provas inscricoes pagamentos cronometragem fotos; do
  senha=$(aleatorio)
  selar dados "banco-$base" kubernetes.io/basic-auth "username=$base" "password=$senha"
  selar largada "banco-$base" kubernetes.io/basic-auth "username=$base" "password=$senha"
done
senha=$(aleatorio)
selar dados banco-funcao-fotos kubernetes.io/basic-auth username=funcao_fotos "password=$senha"
selar largada-funcoes banco-funcao-fotos kubernetes.io/basic-auth username=funcao_fotos "password=$senha"

CHAVE_S3=$(aleatorio); SEGREDO_S3=$(aleatorio)
selar dados seaweedfs-s3 Opaque "s3.json={\"identities\":[{\"name\":\"largada\",\"credentials\":[{\"accessKey\":\"$CHAVE_S3\",\"secretKey\":\"$SEGREDO_S3\"}],\"actions\":[\"Admin\",\"Read\",\"Write\",\"List\",\"Tagging\"]}]}"
CIFRA=$(aleatorio)
for ns in largada largada-funcoes; do
  selar $ns s3 Opaque "S3_CHAVE=$CHAVE_S3" "S3_SEGREDO=$SEGREDO_S3"
  selar $ns cifra-de-dados Opaque "CIFRA_SEGREDO=$CIFRA"
done
selar largada hash-do-cpf Opaque "CPF_HASH_SEGREDO=$(aleatorio)"
selar largada webhook-de-pagamento Opaque "WEBHOOK_SEGREDO=$(aleatorio)"
selar largada chaves-de-canal Opaque "CHAVE_ORGANIZADOR=$(aleatorio)" "CHAVE_CRONOMETRISTA=$(aleatorio)" "CHAVE_FOTOGRAFO=$(aleatorio)"
selar monitoramento grafana-admin Opaque admin-user=admin "admin-password=$(aleatorio)"

git add -A
git commit -qm "segredos selados para este cluster"
git push -q origin HEAD:main
kubectl -n argocd annotate applications --all argocd.argoproj.io/refresh=normal --overwrite >/dev/null
echo "Segredos selados e publicados."

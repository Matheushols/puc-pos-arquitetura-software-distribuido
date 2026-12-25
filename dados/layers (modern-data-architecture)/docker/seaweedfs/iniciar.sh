#!/bin/sh
# Only S3 listens on the network. The master, the filer and the volumes have no password, so they stay on 127.0.0.1.
set -eu
umask 077

# identidade <name> <key> <secret> <actions>
identidade() {
  printf '{"name":"%s","credentials":[{"accessKey":"%s","secretKey":"%s"}],"actions":[%s]}' "$1" "$2" "$3" "$4"
}
{
  printf '{"identities":['
  identidade ingestao "$INGESTAO_S3_CHAVE" "$INGESTAO_S3_SEGREDO" \
    '"Read:lago/bronze/*","Write:lago/bronze/*","List:lago/bronze/*"'
  printf ','
  identidade transformacao "$TRANSFORMACAO_S3_CHAVE" "$TRANSFORMACAO_S3_SEGREDO" \
    '"Read:lago","Write:lago","List:lago","Read:entregas","Write:entregas","List:entregas"'
  printf ','
  identidade consulta "$CONSULTA_S3_CHAVE" "$CONSULTA_S3_SEGREDO" \
    '"Read:lago/ouro/*","List:lago/ouro/*","Read:lago/plataforma/*","List:lago/plataforma/*"'
  printf ']}'
} > /tmp/s3.json

criar_buckets() {
  until wget -qO- http://127.0.0.1:8888/ >/dev/null 2>&1; do sleep 1; done
  for bucket in lago entregas; do
    wget -qO- "http://127.0.0.1:8888/buckets/$bucket/" >/dev/null 2>&1 || echo "s3.bucket.create -name $bucket" | weed shell
  done
}
criar_buckets &

exec weed -logtostderr=true server -dir=/data -ip=127.0.0.1 -ip.bind=127.0.0.1 -filer \
  -s3 -s3.ip.bind=0.0.0.0 -s3.config=/tmp/s3.json -s3.iam=false -s3.port.iceberg=0 \
  -volume.max=100 -master.volumeSizeLimitMB=64 -master.volumePreallocate=false

#!/bin/sh
# Only S3 listens on the network. The master, the filer and the volumes have no password, so they stay on 127.0.0.1.
set -eu
IDENTIDADES=${IDENTIDADES:-/identidades/s3.json}

# The platform rewrites the identities when a domain registers as a consumer: SIGHUP makes SeaweedFS read them again.
recarregar() {
  lida=$(cksum "$IDENTIDADES")
  while sleep 1; do
    atual=$(cksum "$IDENTIDADES")
    [ "$atual" = "$lida" ] || { kill -HUP 1; lida=$atual; }
  done
}
recarregar &

exec weed -logtostderr=true server -dir=/data -ip=127.0.0.1 -ip.bind=127.0.0.1 -filer \
  -s3 -s3.ip.bind=0.0.0.0 -s3.config="$IDENTIDADES" -s3.iam=false -s3.port.iceberg=0 \
  -volume.max=100 -master.volumeSizeLimitMB=64 -master.volumePreallocate=false

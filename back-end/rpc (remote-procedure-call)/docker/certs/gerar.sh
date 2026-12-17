#!/bin/sh
# Test certificates only: a test authority, the services' certificate, one per tracker, the driver's app
# and the operators' panel. Runs once; the volume keeps them.
set -eu
apk add --no-cache openssl >/dev/null
cd /certs
[ -f ca.crt ] && exit 0                      # already generated

openssl req -x509 -newkey rsa:2048 -nodes -days 365 -subj "/CN=Rota Viva CA de teste" \
  -keyout ca.key -out ca.crt 2>/dev/null

emitir() {                                   # $1 = file name, $2 = CN, $3 = SAN
  openssl req -newkey rsa:2048 -nodes -subj "/CN=$2" -keyout "$1.key" -out "$1.csr" 2>/dev/null
  printf "subjectAltName=%s\n" "$3" > "$1.ext"
  openssl x509 -req -in "$1.csr" -CA ca.crt -CAkey ca.key -CAcreateserial -days 365 \
    -extfile "$1.ext" -out "$1.crt" 2>/dev/null
  rm -f "$1.csr" "$1.ext"
}

emitir servico "rotaviva-servicos" "DNS:ingestao,DNS:monitoramento,DNS:central,DNS:envoy,DNS:localhost"
emitir painel-central "painel-central" "DNS:painel-central"
emitir app-motorista "app-motorista" "DNS:app-motorista"
mkdir -p rastreadores
for v in $(seq 1001 1020) 1042; do
  emitir "rastreadores/$v" "veiculo-$v" "DNS:veiculo-$v"
done

# the services, Envoy and the simulator run as uid 10001; the keys are readable only by it
rm -f ca.srl
chown -R 10001:10001 /certs
chmod 644 ./*.crt rastreadores/*.crt
chmod 600 ./*.key rastreadores/*.key
echo "certificados de teste gerados"

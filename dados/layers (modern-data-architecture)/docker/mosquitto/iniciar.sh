#!/bin/sh
# The passwords come from the environment: the file with their hashes never leaves the container.
set -eu
umask 077
rm -f /tmp/senhas
touch /tmp/senhas
for usuario in ingestao bicicletas estacoes app saude; do
  variavel="MQTT_$(echo "$usuario" | tr '[:lower:]' '[:upper:]')_SENHA"
  eval "senha=\${$variavel:?}"
  mosquitto_passwd -b /tmp/senhas "$usuario" "$senha"
done
cp /mosquitto/config/acessos /tmp/acessos
chown mosquitto:mosquitto /tmp/senhas /tmp/acessos /mosquitto/data
exec mosquitto -c /mosquitto/config/mosquitto.conf

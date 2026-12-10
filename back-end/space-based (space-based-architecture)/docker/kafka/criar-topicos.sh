#!/bin/sh
# The data pump (section 9.4): 12 partitions so the writer works in parallel, 7 days to rebuild the database.
set -eu
/opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:9092 --create --if-not-exists \
  --topic plateia.mudancas --partitions 12 --replication-factor 1 \
  --config retention.ms=604800000
echo "Tópico criado."

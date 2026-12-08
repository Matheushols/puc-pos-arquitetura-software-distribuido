#!/bin/sh
# Creates the five area topics (6 partitions, 30 days) and one DLQ per topic (1 partition, 90 days).
set -eu
KT=/opt/kafka/bin/kafka-topics.sh
B=kafka:9092
TRINTA_DIAS=2592000000
NOVENTA_DIAS=7776000000

for t in compras antifraude cashback carteira engajamento; do
  $KT --bootstrap-server $B --create --if-not-exists --topic "$t" \
      --partitions 6 --replication-factor 1 --config retention.ms=$TRINTA_DIAS
  $KT --bootstrap-server $B --create --if-not-exists --topic "$t.dlq" \
      --partitions 1 --replication-factor 1 --config retention.ms=$NOVENTA_DIAS
done
echo "Tópicos criados."

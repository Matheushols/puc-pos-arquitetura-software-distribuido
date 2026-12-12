#!/bin/sh
# Section 21.6: the six topics with 6 partitions and 30 days of retention, and one DLQ each (90 days).
set -eu
KT=/opt/kafka/bin/kafka-topics.sh
B=kafka:9092
for t in catalogo assinaturas aprendizado certificados avaliacoes repasses; do
  $KT --bootstrap-server $B --create --if-not-exists --topic "$t" \
      --partitions 6 --replication-factor 1 --config retention.ms=2592000000
  $KT --bootstrap-server $B --create --if-not-exists --topic "$t.dlq" \
      --partitions 1 --replication-factor 1 --config retention.ms=7776000000
done
echo "Tópicos criados."

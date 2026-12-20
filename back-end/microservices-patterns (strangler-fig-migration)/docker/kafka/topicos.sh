#!/bin/bash
# Every topic is created here, so a misspelled name fails instead of creating a topic nobody reads.
set -euo pipefail

criar() {   # criar <topic> <partitions> [config]
  /opt/kafka/bin/kafka-topics.sh --bootstrap-server kafka:9092 --create --if-not-exists \
    --topic "$1" --partitions "$2" --replication-factor 1 ${3:+--config "$3"}
}

# The saga, keyed by order: the events of one order keep their sequence.
for servico in pedidos estoque pagamentos lojas; do
  criar "balcao.$servico" 3
  criar "balcao.$servico.dlt" 1
  criar "__debezium-heartbeat.outbox-$servico" 1
done

# CDC, keyed by the primary key. Compacted: the last state of each row stays, and a new reader can start from it.
for tabela in produto preco estoque_loja; do
  criar "legado.public.$tabela" 3 cleanup.policy=compact
  criar "legado.public.$tabela.dlt" 1
done
criar "__debezium-heartbeat.legado" 1
criar "__debezium-heartbeat.legado.dlt" 1

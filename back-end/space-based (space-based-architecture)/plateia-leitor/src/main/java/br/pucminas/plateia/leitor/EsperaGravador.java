package br.pucminas.plateia.leitor;

import br.pucminas.plateia.modelo.Mudanca;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.ListOffsetsResult;
import org.apache.kafka.clients.admin.OffsetSpec;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;

/**
 * Section 9.5: before reading, wait until the data writer consumed everything in the pump, so the grid is never
 * loaded from a database that is still behind. After a crash of every unit, this is what brings back the last paid
 * sales: they are in Kafka (section 10.4) and reach the database before the grid is rebuilt (T19).
 */
public class EsperaGravador {

    private static final Logger LOG = LoggerFactory.getLogger(EsperaGravador.class);

    private final PropriedadesLeitor propriedades;

    public EsperaGravador(PropriedadesLeitor propriedades) {
        this.propriedades = propriedades;
    }

    public void esperarAtrasoZerar() throws InterruptedException {
        try (AdminClient admin = AdminClient.create(Map.of(
                AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, propriedades.kafkaBootstrap()))) {
            long atraso;
            while ((atraso = atraso(admin)) > 0) {
                LOG.info("Gravador ainda tem {} mudanças para aplicar; esperando", atraso);
                Thread.sleep(propriedades.intervaloEspera());
            }
            LOG.info("Gravador em dia com a bomba de dados");
        }
    }

    private long atraso(AdminClient admin) throws InterruptedException {
        try {
            var particoes = admin.describeTopics(java.util.List.of(Mudanca.TOPICO)).allTopicNames().get()
                    .get(Mudanca.TOPICO).partitions().stream()
                    .map(p -> new TopicPartition(Mudanca.TOPICO, p.partition()))
                    .toList();
            Map<TopicPartition, ListOffsetsResult.ListOffsetsResultInfo> finais = admin.listOffsets(
                    particoes.stream().collect(Collectors.toMap(p -> p, p -> OffsetSpec.latest()))).all().get();
            Map<TopicPartition, OffsetAndMetadata> consumidos = admin
                    .listConsumerGroupOffsets(propriedades.grupoGravador()).partitionsToOffsetAndMetadata().get();
            return atraso(finais.entrySet().stream()
                    .collect(Collectors.toMap(Map.Entry::getKey, e -> e.getValue().offset())), consumidos);
        } catch (ExecutionException e) {
            LOG.warn("Kafka ainda indisponível para medir o atraso: {}", e.getCause().getMessage());
            return Long.MAX_VALUE;
        }
    }

    /** Messages written to each partition and not yet committed by the writer's group. */
    static long atraso(Map<TopicPartition, Long> finais, Map<TopicPartition, OffsetAndMetadata> consumidos) {
        return finais.entrySet().stream().mapToLong(fim -> {
            OffsetAndMetadata consumido = consumidos.get(fim.getKey());
            return fim.getValue() - (consumido == null ? 0 : consumido.offset());
        }).sum();
    }
}

package br.pucminas.trilha.testes;

import br.pucminas.trilha.plataforma.eventos.Envelope;
import br.pucminas.trilha.plataforma.eventos.EventoIlegivelException;
import br.pucminas.trilha.plataforma.eventos.JsonEventos;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.PartitionInfo;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.awaitility.Awaitility;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

/**
 * Watches every topic and every DLQ from the beginning, outside any consumer group, so a test can wait for an event
 * and count how many times it was published. Events are read into the test's own classes, as a consumer would.
 */
public final class EventosPublicados implements AutoCloseable {

    private static final Duration ESPERA_PADRAO = Duration.ofSeconds(30);

    private final List<ConsumerRecord<String, String>> registros = new CopyOnWriteArrayList<>();
    private final Thread leitura;
    private volatile boolean ativo = true;

    private EventosPublicados(String kafka) {
        leitura = Thread.ofPlatform().daemon().name("eventos-publicados").start(() -> ler(kafka));
    }

    public static EventosPublicados observar() {
        return new EventosPublicados(InfraTrilha.kafka());
    }

    /** Every envelope of that type already published (DLQs excluded), in arrival order. */
    public List<Envelope> envelopes(String tipo) {
        List<Envelope> encontrados = new ArrayList<>();
        for (ConsumerRecord<String, String> registro : registros) {
            if (registro.topic().endsWith(".dlq")) {
                continue;
            }
            Envelope envelope = legivel(registro.value());
            if (envelope != null && envelope.tipo().equals(tipo)) {
                encontrados.add(envelope);
            }
        }
        return encontrados;
    }

    public <T> List<T> todos(Class<T> classe, Predicate<T> filtro) {
        return envelopes(classe.getSimpleName()).stream()
                .map(envelope -> envelope.dadosComo(classe))
                .filter(filtro)
                .toList();
    }

    /** Waits for the first event of the type that matches, and returns its data. */
    public <T> T aguardar(Class<T> classe, Predicate<T> filtro) {
        return Awaitility.await().atMost(ESPERA_PADRAO).pollInterval(Duration.ofMillis(100))
                .until(() -> todos(classe, filtro), lista -> !lista.isEmpty())
                .getFirst();
    }

    /** The envelope of the first event of the type that matches: to check correlation and traceparent. */
    public <T> Envelope aguardarEnvelope(Class<T> classe, Predicate<T> filtro) {
        return Awaitility.await().atMost(ESPERA_PADRAO).pollInterval(Duration.ofMillis(100))
                .until(() -> envelopes(classe.getSimpleName()).stream()
                        .filter(envelope -> filtro.test(envelope.dadosComo(classe))).toList(), lista -> !lista.isEmpty())
                .getFirst();
    }

    /** Raw records that reached the dead letter topic of a topic. */
    public List<ConsumerRecord<String, String>> naDlq(String topico) {
        return registros.stream().filter(r -> r.topic().equals(topico + ".dlq")).toList();
    }

    public List<ConsumerRecord<String, String>> registros(String topico) {
        return registros.stream().filter(r -> r.topic().equals(topico)).toList();
    }

    private static Envelope legivel(String valor) {
        try {
            return JsonEventos.ler(valor);
        } catch (EventoIlegivelException e) {
            return null;
        }
    }

    private void ler(String kafka) {
        try (KafkaConsumer<String, String> consumidor = new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka,
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false))) {
            Collection<TopicPartition> particoes = particoes(consumidor);
            consumidor.assign(particoes);
            consumidor.seekToBeginning(particoes);
            while (ativo) {
                consumidor.poll(Duration.ofMillis(100)).forEach(registros::add);
            }
        }
    }

    private static Collection<TopicPartition> particoes(KafkaConsumer<String, String> consumidor) {
        List<TopicPartition> particoes = new ArrayList<>();
        for (String topico : InfraTrilha.TOPICOS) {
            for (String nome : List.of(topico, topico + ".dlq")) {
                for (PartitionInfo particao : consumidor.partitionsFor(nome)) {
                    particoes.add(new TopicPartition(nome, particao.partition()));
                }
            }
        }
        return particoes;
    }

    @Override
    public void close() throws InterruptedException {
        ativo = false;
        leitura.join(Duration.ofSeconds(5));
    }
}

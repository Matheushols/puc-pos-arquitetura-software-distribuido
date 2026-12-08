package br.pucminas.volta.testes;

import br.pucminas.volta.eventos.Envelope;
import br.pucminas.volta.eventos.Evento;
import br.pucminas.volta.eventos.EventoIlegivelException;
import br.pucminas.volta.eventos.JsonEventos;
import br.pucminas.volta.eventos.Topico;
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
 * Watches every area topic and every DLQ from the beginning, outside any consumer group, so tests can wait for an
 * event and count how many times it was published.
 */
public final class EventosPublicados implements AutoCloseable {

    private static final Duration ESPERA_PADRAO = Duration.ofSeconds(30);

    private final List<ConsumerRecord<String, String>> registros = new CopyOnWriteArrayList<>();
    private final Thread leitura;
    private volatile boolean ativo = true;

    private EventosPublicados(String kafka) {
        leitura = Thread.ofPlatform().daemon().name("eventos-publicados").start(() -> ler(kafka));
    }

    public static EventosPublicados observar(InfraVolta infra) {
        return new EventosPublicados(infra.kafka());
    }

    /** Every event of that type already published, in arrival order. */
    public <T extends Evento> List<Envelope<T>> todos(Class<T> tipo) {
        List<Envelope<T>> encontrados = new ArrayList<>();
        for (ConsumerRecord<String, String> registro : registros) {
            if (registro.topic().endsWith(Topico.SUFIXO_DLQ)) {
                continue;
            }
            Envelope<Evento> envelope = legivel(registro.value());
            if (envelope != null && tipo.isInstance(envelope.dados())) {
                @SuppressWarnings("unchecked")
                Envelope<T> doTipo = (Envelope<T>) (Envelope<?>) envelope;
                encontrados.add(doTipo);
            }
        }
        return encontrados;
    }

    public <T extends Evento> List<Envelope<T>> todos(Class<T> tipo, Predicate<T> filtro) {
        return todos(tipo).stream().filter(envelope -> filtro.test(envelope.dados())).toList();
    }

    /** Waits for the first event of the type that matches, and returns it. */
    public <T extends Evento> Envelope<T> aguardar(Class<T> tipo, Predicate<T> filtro) {
        return Awaitility.await().atMost(ESPERA_PADRAO).pollInterval(Duration.ofMillis(100))
                .until(() -> todos(tipo, filtro), lista -> !lista.isEmpty())
                .getFirst();
    }

    /** Tests also publish broken messages on purpose; those are not events. */
    private static Envelope<Evento> legivel(String valor) {
        try {
            return JsonEventos.ler(valor);
        } catch (EventoIlegivelException e) {
            return null;
        }
    }

    /** Raw records that reached the dead letter topic of an area. */
    public List<ConsumerRecord<String, String>> naDlq(Topico topico) {
        return registros.stream().filter(r -> r.topic().equals(topico.dlq())).toList();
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
        for (Topico topico : Topico.values()) {
            for (String nome : List.of(topico.nome(), topico.dlq())) {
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

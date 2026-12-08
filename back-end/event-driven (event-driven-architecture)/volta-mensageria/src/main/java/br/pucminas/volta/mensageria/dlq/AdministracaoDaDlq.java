package br.pucminas.volta.mensageria.dlq;

import br.pucminas.volta.eventos.JsonEventos;
import br.pucminas.volta.eventos.Topico;
import br.pucminas.volta.mensageria.ConfiguracaoMensageria;
import com.fasterxml.jackson.databind.JsonNode;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.header.Header;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Reads a dead letter topic from the start without joining any consumer group, and sends an event back to its
 * original topic. Resending is safe because every consumer is idempotent (section 10.4).
 */
@Component
public class AdministracaoDaDlq {

    private static final Duration ESPERA_LEITURA = Duration.ofMillis(500);

    private final ConsumerFactory<String, String> consumidores;
    private final KafkaTemplate<String, String> kafka;

    public AdministracaoDaDlq(ConsumerFactory<String, String> consumidores, KafkaTemplate<String, String> kafka) {
        this.consumidores = consumidores;
        this.kafka = kafka;
    }

    public List<EventoNaDlq> listar(Topico topico) {
        return lerDlq(topico).stream().map(AdministracaoDaDlq::descrever).toList();
    }

    /** @return the resent event, or empty if the DLQ of the topic does not have it */
    public Optional<EventoNaDlq> reenviar(Topico topico, UUID eventoId) {
        Optional<ConsumerRecord<String, String>> registro = lerDlq(topico).stream()
                .filter(r -> eventoId.equals(eventoIdDe(r.value())))
                .reduce((primeiro, ultimo) -> ultimo);
        registro.ifPresent(r -> enviar(topico.nome(), r));
        return registro.map(AdministracaoDaDlq::descrever);
    }

    private List<ConsumerRecord<String, String>> lerDlq(Topico topico) {
        TopicPartition particao = new TopicPartition(topico.dlq(), 0);
        List<ConsumerRecord<String, String>> registros = new ArrayList<>();
        try (Consumer<String, String> leitor = consumidores.createConsumer("volta-admin-dlq", "admin-dlq")) {
            leitor.assign(List.of(particao));
            leitor.seekToBeginning(List.of(particao));
            long fim = leitor.endOffsets(List.of(particao)).get(particao);
            while (leitor.position(particao) < fim) {
                leitor.poll(ESPERA_LEITURA).records(particao).forEach(registros::add);
            }
        }
        return registros;
    }

    private void enviar(String topico, ConsumerRecord<String, String> registro) {
        try {
            kafka.send(topico, registro.key(), registro.value()).get(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Reenvio interrompido.", e);
        } catch (ExecutionException | TimeoutException e) {
            throw new IllegalStateException("Kafka não confirmou o reenvio.", e);
        }
    }

    private static EventoNaDlq descrever(ConsumerRecord<String, String> registro) {
        Optional<JsonNode> envelope = arvore(registro.value());
        return new EventoNaDlq(registro.offset(),
                eventoIdDe(registro.value()),
                envelope.map(e -> e.path("tipo").asText(null)).orElse(null),
                registro.key(),
                cabecalho(registro, KafkaHeaders.DLT_ORIGINAL_TOPIC),
                cabecalho(registro, ConfiguracaoMensageria.CABECALHO_CONSUMIDOR),
                cabecalho(registro, KafkaHeaders.DLT_EXCEPTION_CAUSE_FQCN) + ": "
                        + cabecalho(registro, KafkaHeaders.DLT_EXCEPTION_MESSAGE),
                Instant.ofEpochMilli(registro.timestamp()));
    }

    private static UUID eventoIdDe(String valor) {
        return arvore(valor)
                .map(e -> e.path("eventoId").asText(""))
                .filter(id -> !id.isBlank())
                .flatMap(AdministracaoDaDlq::uuid)
                .orElse(null);
    }

    private static Optional<JsonNode> arvore(String valor) {
        try {
            return Optional.of(JsonEventos.mapper().readTree(valor));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private static Optional<UUID> uuid(String texto) {
        try {
            return Optional.of(UUID.fromString(texto));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private static String cabecalho(ConsumerRecord<String, String> registro, String nome) {
        Header cabecalho = registro.headers().lastHeader(nome);
        return cabecalho == null ? null : new String(cabecalho.value(), StandardCharsets.UTF_8);
    }
}

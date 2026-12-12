package br.pucminas.trilha.plataforma.outbox;

import br.pucminas.trilha.plataforma.rastreamento.Rastreamento;
import io.opentelemetry.context.Scope;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Sends outbox rows to Kafka in order. Each send runs inside the trace of the request that wrote the event, so the
 * agent's Kafka span becomes a child of it and the {@code traceparent} header carries the trace on (section 12.1).
 */
public class EnvioDeEventos {

    private static final Logger LOG = LoggerFactory.getLogger(EnvioDeEventos.class);
    private static final long ESPERA_KAFKA_SEGUNDOS = 10;

    private final KafkaTemplate<String, String> kafka;

    public EnvioDeEventos(KafkaTemplate<String, String> kafka) {
        this.kafka = kafka;
    }

    /** Sends the whole batch, then waits; it stops at the first failure, so nothing after it counts as sent. */
    public List<UUID> enviarEmOrdem(List<EventoDeSaida> eventos) {
        List<CompletableFuture<SendResult<String, String>>> envios = new ArrayList<>();
        List<UUID> enviados = new ArrayList<>();
        try {
            for (EventoDeSaida evento : eventos) {
                envios.add(enviar(evento));
            }
            for (int i = 0; i < envios.size(); i++) {
                envios.get(i).get(ESPERA_KAFKA_SEGUNDOS, TimeUnit.SECONDS);
                enviados.add(eventos.get(i).eventoId());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            LOG.warn("Kafka indisponível: {} evento(s) seguem na outbox. {}", eventos.size() - enviados.size(),
                    e.getMessage());
        }
        return enviados;
    }

    private CompletableFuture<SendResult<String, String>> enviar(EventoDeSaida evento) {
        ProducerRecord<String, String> registro = new ProducerRecord<>(evento.topico(), evento.chave(), evento.envelope());
        if (evento.traceparent() != null) {
            // The agent replaces it with its own child span; without the agent the original trace still travels.
            registro.headers().add(Rastreamento.CABECALHO, evento.traceparent().getBytes(StandardCharsets.UTF_8));
        }
        try (Scope ignorado = Rastreamento.contextoDe(evento.traceparent()).makeCurrent()) {
            return kafka.send(registro);
        }
    }
}

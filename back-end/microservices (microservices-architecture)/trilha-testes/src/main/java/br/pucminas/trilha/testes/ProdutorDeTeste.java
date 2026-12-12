package br.pucminas.trilha.testes;

import br.pucminas.trilha.plataforma.eventos.Envelope;
import br.pucminas.trilha.plataforma.eventos.Evento;
import br.pucminas.trilha.plataforma.eventos.JsonEventos;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutionException;

/** Puts events straight on a topic, as another service would, to test one consumer in isolation (section 20.1). */
public final class ProdutorDeTeste implements AutoCloseable {

    private final KafkaProducer<String, String> produtor;

    public ProdutorDeTeste() {
        produtor = new KafkaProducer<>(Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, InfraTrilha.kafka(),
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class));
    }

    /** Wraps the event in a new envelope and publishes it. */
    public Envelope publicar(Evento evento) {
        Envelope envelope = Envelope.de(evento, UUID.randomUUID(), null, Instant.now());
        publicar(evento, envelope);
        return envelope;
    }

    /** Publishes a given envelope again: used to deliver the same event twice. */
    public void publicar(Evento evento, Envelope envelope) {
        publicarTexto(evento.topico(), evento.chave(), JsonEventos.escrever(envelope));
    }

    /** Any text, valid or not: used to deliver broken messages. */
    public void publicarTexto(String topico, String chave, String texto) {
        try {
            produtor.send(new ProducerRecord<>(topico, chave, texto)).get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Kafka recusou o evento de teste.", e);
        }
    }

    @Override
    public void close() {
        produtor.close();
    }
}

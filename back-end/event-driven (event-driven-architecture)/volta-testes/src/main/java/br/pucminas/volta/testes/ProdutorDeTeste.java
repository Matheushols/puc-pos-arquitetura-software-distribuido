package br.pucminas.volta.testes;

import br.pucminas.volta.eventos.Envelope;
import br.pucminas.volta.eventos.JsonEventos;
import br.pucminas.volta.eventos.Topico;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;

import java.util.Map;
import java.util.concurrent.ExecutionException;

/** Puts events straight on a topic, as another service would, to test one consumer in isolation (section 19.1). */
public final class ProdutorDeTeste implements AutoCloseable {

    private final KafkaProducer<String, String> produtor;

    public ProdutorDeTeste(InfraVolta infra) {
        produtor = new KafkaProducer<>(Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, infra.kafka(),
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class));
    }

    public void publicar(Envelope<?> envelope) {
        publicarTexto(envelope.topico(), envelope.chave(), JsonEventos.escrever(envelope));
    }

    /** Any text, valid or not: used to deliver broken messages (T25). */
    public void publicarTexto(Topico topico, String chave, String texto) {
        try {
            produtor.send(new ProducerRecord<>(topico.nome(), chave, texto)).get();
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

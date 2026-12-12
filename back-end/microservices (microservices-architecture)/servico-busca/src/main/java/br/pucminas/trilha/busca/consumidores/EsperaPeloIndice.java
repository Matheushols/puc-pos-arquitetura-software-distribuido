package br.pucminas.trilha.busca.consumidores;

import br.pucminas.trilha.plataforma.consumo.EventoRejeitadoException;
import br.pucminas.trilha.plataforma.eventos.EventoIlegivelException;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.header.internals.RecordHeaders;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

import java.nio.charset.StandardCharsets;

/**
 * Section 17.6: when OpenSearch is down, the events wait in Kafka and are applied when it comes back. So the Busca
 * retries without limit instead of sending them to the DLQ; only an unreadable event goes there.
 */
@Configuration
public class EsperaPeloIndice {

    @Bean
    CommonErrorHandler tratadorDeErrosDosConsumidores(KafkaTemplate<String, String> kafka,
                                                      @Value("${spring.application.name}") String consumidor) {
        DeadLetterPublishingRecoverer paraDlq = new DeadLetterPublishingRecoverer(kafka,
                (registro, erro) -> new TopicPartition(registro.topic() + ".dlq", 0));
        paraDlq.setHeadersFunction((registro, erro) -> {
            RecordHeaders cabecalhos = new RecordHeaders();
            cabecalhos.add("trilha-consumidor", consumidor.getBytes(StandardCharsets.UTF_8));
            return cabecalhos;
        });
        DefaultErrorHandler tratador = new DefaultErrorHandler(paraDlq,
                new FixedBackOff(5_000, FixedBackOff.UNLIMITED_ATTEMPTS));
        tratador.addNotRetryableExceptions(EventoIlegivelException.class, EventoRejeitadoException.class);
        return tratador;
    }
}

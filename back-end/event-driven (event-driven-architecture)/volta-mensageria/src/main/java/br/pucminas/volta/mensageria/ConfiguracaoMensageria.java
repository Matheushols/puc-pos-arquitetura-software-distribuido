package br.pucminas.volta.mensageria;

import br.pucminas.volta.eventos.EventoIlegivelException;
import br.pucminas.volta.eventos.Topico;
import br.pucminas.volta.mensageria.consumo.BackOffEmSequencia;
import br.pucminas.volta.mensageria.consumo.EventoRejeitadoException;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.header.internals.RecordHeaders;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.nio.charset.StandardCharsets;
import java.time.Clock;

/**
 * Everything a service needs to publish and consume events safely (section 10). Spring Boot applies the
 * error handler below to every {@code @KafkaListener} of the service.
 */
@AutoConfiguration
@EnableScheduling
@EnableConfigurationProperties(MensageriaProperties.class)
@ComponentScan(basePackages = {
        "br.pucminas.volta.mensageria.outbox",
        "br.pucminas.volta.mensageria.consumo",
        "br.pucminas.volta.mensageria.dlq",
        "br.pucminas.volta.mensageria.redis"})
public class ConfiguracaoMensageria {

    /** Header that tells which consumer group gave up on the event. */
    public static final String CABECALHO_CONSUMIDOR = "volta-consumidor";

    @Bean
    @ConditionalOnMissingBean(Clock.class)
    Clock relogio() {
        return Clock.systemUTC();
    }

    /**
     * Section 10.4: temporary errors get the configured retries (1, 5 and 30 seconds), then the event goes to
     * {@code <topic>.dlq}. Unreadable events and broken state rules go there at once. Either way the partition moves on.
     */
    @Bean
    CommonErrorHandler tratadorDeErrosDosConsumidores(KafkaTemplate<String, String> kafka, MensageriaProperties propriedades,
                                                      @Value("${spring.application.name}") String consumidor) {
        DeadLetterPublishingRecoverer paraDlq = new DeadLetterPublishingRecoverer(kafka,
                (registro, erro) -> new TopicPartition(registro.topic() + Topico.SUFIXO_DLQ, 0));
        paraDlq.setHeadersFunction((registro, erro) -> {
            RecordHeaders cabecalhos = new RecordHeaders();
            cabecalhos.add(CABECALHO_CONSUMIDOR, consumidor.getBytes(StandardCharsets.UTF_8));
            return cabecalhos;
        });
        DefaultErrorHandler tratador = new DefaultErrorHandler(paraDlq,
                new BackOffEmSequencia(propriedades.consumidor().tentativas()));
        tratador.addNotRetryableExceptions(EventoIlegivelException.class, EventoRejeitadoException.class);
        return tratador;
    }
}

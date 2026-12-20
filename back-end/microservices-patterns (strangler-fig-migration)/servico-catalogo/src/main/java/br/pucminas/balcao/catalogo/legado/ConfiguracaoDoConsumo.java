package br.pucminas.balcao.catalogo.legado;

import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

/** While the index is out, the same change is tried until it comes back: the topic keeps the rest (section 12.4). */
@Configuration
class ConfiguracaoDoConsumo {

    private static final Logger LOG = LoggerFactory.getLogger(ConfiguracaoDoConsumo.class);

    @Bean
    DefaultErrorHandler tratadorDeFalhas(KafkaTemplate<String, String> kafka) {
        DeadLetterPublishingRecoverer naoEntregues = new DeadLetterPublishingRecoverer(kafka, (mensagem, erro) -> {
            LOG.error("ALERTA: mudança de {} não processada, enviada para {}.dlt", mensagem.topic(), mensagem.topic(), erro);
            return new TopicPartition(mensagem.topic() + ".dlt", 0);
        });
        DefaultErrorHandler tratador =
                new DefaultErrorHandler(naoEntregues, new FixedBackOff(5_000, FixedBackOff.UNLIMITED_ATTEMPTS));
        tratador.addNotRetryableExceptions(MudancaInvalidaException.class);
        return tratador;
    }
}

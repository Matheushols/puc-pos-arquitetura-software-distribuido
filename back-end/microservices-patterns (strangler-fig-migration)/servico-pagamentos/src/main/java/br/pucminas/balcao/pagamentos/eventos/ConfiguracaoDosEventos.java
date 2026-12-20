package br.pucminas.balcao.pagamentos.eventos;

import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.ExponentialBackOff;

import java.time.Clock;

/** Section 12.4: a passing failure is tried again for a minute; a permanent one goes to the dead letter topic. */
@Configuration
class ConfiguracaoDosEventos {

    private static final Logger LOG = LoggerFactory.getLogger(ConfiguracaoDosEventos.class);

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }

    @Bean
    DefaultErrorHandler tratadorDeFalhas(KafkaTemplate<String, String> kafka) {
        ExponentialBackOff espera = new ExponentialBackOff(200, 2);
        espera.setMaxInterval(5_000);
        espera.setMaxElapsedTime(60_000);
        DeadLetterPublishingRecoverer naoEntregues = new DeadLetterPublishingRecoverer(kafka, (mensagem, erro) -> {
            LOG.error("ALERTA: evento de {} não processado, chave {}, enviado para {}.dlt",
                    mensagem.topic(), mensagem.key(), mensagem.topic(), erro);
            return new TopicPartition(mensagem.topic() + ".dlt", 0);
        });
        DefaultErrorHandler tratador = new DefaultErrorHandler(naoEntregues, espera);
        tratador.addNotRetryableExceptions(EventoInvalidoException.class);
        return tratador;
    }
}

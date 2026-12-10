package br.pucminas.plateia.gravador;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class ConfiguracaoGravador {

    /** With the database away, the batch is retried every 2 seconds for as long as it takes: nothing is dropped. */
    @Bean
    CommonErrorHandler tratadorDeErros() {
        return new DefaultErrorHandler(new FixedBackOff(2_000, FixedBackOff.UNLIMITED_ATTEMPTS));
    }
}

package br.pucminas.lastro.aplicacao;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Configuration
@EnableConfigurationProperties(LastroProperties.class)
public class ConfiguracaoLastro {

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }

    /** One virtual thread per import; the pipeline then starts one more per filter. */
    @Bean(destroyMethod = "close")
    ExecutorService executorDeImportacoes() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }
}

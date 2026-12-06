package br.pucminas.lastro.aplicacao;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
@EnableConfigurationProperties(LastroProperties.class)
public class ConfiguracaoLastro {

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }
}

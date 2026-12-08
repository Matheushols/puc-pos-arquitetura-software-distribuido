package br.pucminas.volta.entrada;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class ConfiguracaoEntrada {

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }
}

package br.pucminas.aval.contratos;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
class ConfiguracaoContratos {

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }
}

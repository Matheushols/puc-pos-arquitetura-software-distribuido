package br.pucminas.rotaviva.simulador;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class ConfiguracaoSimulador {

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }
}

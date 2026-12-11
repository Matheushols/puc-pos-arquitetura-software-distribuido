package br.pucminas.aval.credito;

import br.pucminas.aval.comum.seguranca.HashDeCpf;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
class ConfiguracaoCredito {

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }

    @Bean
    HashDeCpf hashDeCpf(CreditoProperties propriedades) {
        return new HashDeCpf(propriedades.segredoCpf());
    }
}

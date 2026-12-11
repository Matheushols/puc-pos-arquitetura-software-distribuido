package br.pucminas.aval.clientes;

import br.pucminas.aval.comum.seguranca.Cifrador;
import br.pucminas.aval.comum.seguranca.HashDeCpf;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
class ConfiguracaoClientes {

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }

    @Bean
    HashDeCpf hashDeCpf(ClientesProperties propriedades) {
        return new HashDeCpf(propriedades.segredoCpf());
    }

    @Bean
    Cifrador cifrador(ClientesProperties propriedades) {
        return new Cifrador(propriedades.segredoCifra());
    }
}

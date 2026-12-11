package br.pucminas.aval.pagamentos;

import br.pucminas.aval.comum.seguranca.Cifrador;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
class ConfiguracaoPagamentos {

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }

    @Bean
    Cifrador cifrador(PagamentosProperties propriedades) {
        return new Cifrador(propriedades.segredoCifra());
    }
}

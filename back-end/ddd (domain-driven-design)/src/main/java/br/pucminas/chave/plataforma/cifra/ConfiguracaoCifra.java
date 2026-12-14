package br.pucminas.chave.plataforma.cifra;

import br.pucminas.chave.plataforma.PropriedadesDaPlataforma;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class ConfiguracaoCifra {

    @Bean
    Cifrador cifrador(PropriedadesDaPlataforma propriedades) {
        return new Cifrador(propriedades.chaveCifraDados());
    }
}

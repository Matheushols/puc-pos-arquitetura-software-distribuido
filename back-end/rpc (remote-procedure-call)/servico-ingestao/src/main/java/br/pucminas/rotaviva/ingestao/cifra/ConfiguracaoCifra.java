package br.pucminas.rotaviva.ingestao.cifra;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import br.pucminas.rotaviva.ingestao.PropriedadesIngestao;

@Configuration
class ConfiguracaoCifra {

    @Bean
    Cifrador cifrador(PropriedadesIngestao propriedades) {
        return new Cifrador(propriedades.chaveCifra());
    }
}

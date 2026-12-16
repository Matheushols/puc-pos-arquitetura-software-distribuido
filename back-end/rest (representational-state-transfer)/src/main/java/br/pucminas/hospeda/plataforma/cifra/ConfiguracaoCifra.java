package br.pucminas.hospeda.plataforma.cifra;

import br.pucminas.hospeda.plataforma.PropriedadesHospeda;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class ConfiguracaoCifra {

    @Bean
    Cifrador cifrador(PropriedadesHospeda propriedades) {
        return new Cifrador(propriedades.chaveCifraDados());
    }
}

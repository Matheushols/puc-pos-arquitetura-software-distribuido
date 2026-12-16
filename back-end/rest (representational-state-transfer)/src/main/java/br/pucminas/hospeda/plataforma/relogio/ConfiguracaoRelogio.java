package br.pucminas.hospeda.plataforma.relogio;

import br.pucminas.hospeda.plataforma.PropriedadesHospeda;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.OffsetDateTime;

@Configuration
class ConfiguracaoRelogio {

    @Bean
    RelogioAjustavel relogio(PropriedadesHospeda propriedades) {
        RelogioAjustavel relogio = new RelogioAjustavel(propriedades.fuso());
        String inicio = propriedades.relogio().inicio();
        if (inicio != null && !inicio.isBlank()) {
            relogio.ajustarPara(OffsetDateTime.parse(inicio).toInstant());
        }
        return relogio;
    }
}

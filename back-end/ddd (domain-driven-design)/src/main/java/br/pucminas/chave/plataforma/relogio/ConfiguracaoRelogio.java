package br.pucminas.chave.plataforma.relogio;

import br.pucminas.chave.plataforma.PropriedadesDaPlataforma;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.OffsetDateTime;

@Configuration
class ConfiguracaoRelogio {

    @Bean
    RelogioAjustavel relogio(PropriedadesDaPlataforma propriedades) {
        RelogioAjustavel relogio = new RelogioAjustavel(propriedades.fuso());
        String inicio = propriedades.relogio() == null ? null : propriedades.relogio().inicio();
        if (inicio != null && !inicio.isBlank()) {
            relogio.ajustarPara(OffsetDateTime.parse(inicio).toInstant());
        }
        return relogio;
    }
}

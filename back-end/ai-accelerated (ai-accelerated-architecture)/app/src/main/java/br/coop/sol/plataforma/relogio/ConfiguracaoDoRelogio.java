package br.coop.sol.plataforma.relogio;

import br.coop.sol.plataforma.PropriedadesDoSol;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.OffsetDateTime;

@Configuration
class ConfiguracaoDoRelogio {

    @Bean
    RelogioAjustavel relogio(PropriedadesDoSol propriedades) {
        RelogioAjustavel relogio = new RelogioAjustavel(propriedades.fuso());
        String inicio = propriedades.relogio().inicio();
        if (inicio != null && !inicio.isBlank()) {
            relogio.ajustarPara(OffsetDateTime.parse(inicio).toInstant());
        }
        return relogio;
    }
}

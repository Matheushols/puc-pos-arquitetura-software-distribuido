package br.pucminas.pulso.acesso.config;

import br.pucminas.pulso.acesso.dominio.DecisorAcesso;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;

@Configuration
public class ConfiguracaoAcesso {

    @Bean
    @ConditionalOnMissingBean
    Clock relogioDoSistema(@Value("${pulso.fuso-horario}") String fuso) {
        return Clock.system(ZoneId.of(fuso));
    }

    @Bean
    DecisorAcesso decisorAcesso(@Value("${pulso.acesso.antipassagem-dupla-segundos}") long segundos) {
        return new DecisorAcesso(Duration.ofSeconds(segundos));
    }
}

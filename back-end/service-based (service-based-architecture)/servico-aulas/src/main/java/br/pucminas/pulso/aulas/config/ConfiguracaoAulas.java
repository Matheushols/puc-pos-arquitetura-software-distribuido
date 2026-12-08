package br.pucminas.pulso.aulas.config;

import br.pucminas.pulso.aulas.negocio.ServicoFila;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class ConfiguracaoAulas {

    @Bean
    @ConditionalOnMissingBean
    Clock relogioDoSistema(@Value("${pulso.fuso-horario}") String fuso) {
        return Clock.system(ZoneId.of(fuso));
    }

    /** The waiting list rules are plain Java (section 18.1); Spring only hands them to the services. */
    @Bean
    ServicoFila servicoFila() {
        return new ServicoFila();
    }

    /** Tests turn the jobs off and call them directly, with a controlled clock. */
    @Configuration
    @EnableScheduling
    @ConditionalOnProperty(name = "pulso.agendamento.habilitado", havingValue = "true")
    static class Agendamento {
    }
}

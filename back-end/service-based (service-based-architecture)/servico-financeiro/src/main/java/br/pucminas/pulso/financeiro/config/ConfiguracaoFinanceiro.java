package br.pucminas.pulso.financeiro.config;

import br.pucminas.pulso.financeiro.dominio.CalculadoraEncargos;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class ConfiguracaoFinanceiro {

    @Bean
    @ConditionalOnMissingBean
    Clock relogioDoSistema(@Value("${pulso.fuso-horario}") String fuso) {
        return Clock.system(ZoneId.of(fuso));
    }

    /** Section 6.1, deployability: changing the rates only touches this service's configuration. */
    @Bean
    CalculadoraEncargos calculadoraEncargos(@Value("${pulso.financeiro.multa-percentual}") BigDecimal multa,
                                            @Value("${pulso.financeiro.juros-mensal-percentual}") BigDecimal juros) {
        return new CalculadoraEncargos(multa, juros);
    }

    /** Tests turn the jobs off and call them directly, with a controlled clock. */
    @Configuration
    @EnableScheduling
    @ConditionalOnProperty(name = "pulso.agendamento.habilitado", havingValue = "true")
    static class Agendamento {
    }
}

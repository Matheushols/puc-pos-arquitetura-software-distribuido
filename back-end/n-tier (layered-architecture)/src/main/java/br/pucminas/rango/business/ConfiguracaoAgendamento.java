package br.pucminas.rango.business;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Scheduled jobs run unless {@code rango.agendamento.habilitado=false} (used by the tests). */
@Configuration
@EnableScheduling
@ConditionalOnProperty(prefix = "rango.agendamento", name = "habilitado", havingValue = "true", matchIfMissing = true)
public class ConfiguracaoAgendamento {
}

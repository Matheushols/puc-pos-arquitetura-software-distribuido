package br.pucminas.navalha.agendador;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** The jobs of the "Sistema" actor (section 2). Tests turn them off and call the model directly. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "navalha.agendador.habilitado", havingValue = "true", matchIfMissing = true)
class ConfiguracaoAgendador {
}

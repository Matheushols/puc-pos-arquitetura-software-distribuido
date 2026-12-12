package br.pucminas.navalha.agendador;

import br.pucminas.navalha.modelo.servicos.ServicoAgenda;
import br.pucminas.navalha.notificacao.EnvioEmail;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** RF14: every minute, the reminder of the bookings that start within the next 24 hours. */
@Component
@ConditionalOnProperty(name = "navalha.agendador.habilitado", havingValue = "true", matchIfMissing = true)
public class LembreteJob {

    private static final Logger LOG = LoggerFactory.getLogger(LembreteJob.class);

    private final ServicoAgenda agenda;
    private final EnvioEmail email;

    public LembreteJob(ServicoAgenda agenda, EnvioEmail email) {
        this.agenda = agenda;
        this.email = email;
    }

    @Scheduled(fixedDelayString = "PT1M", initialDelayString = "PT20S")
    public void enviarLembretes() {
        for (long id : agenda.lembretesPendentes()) {
            try {
                email.lembrete(id);
                agenda.registrarLembrete(id);
            } catch (RuntimeException e) {
                LOG.warn("Lembrete do agendamento {} não enviado; nova tentativa no próximo minuto", id, e);
            }
        }
    }
}

package br.pucminas.navalha.agendador;

import br.pucminas.navalha.modelo.servicos.ServicoAgenda;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** RN10: every 30 seconds, expire the bookings whose deposit was not paid within 15 minutes. */
@Component
@ConditionalOnProperty(name = "navalha.agendador.habilitado", havingValue = "true", matchIfMissing = true)
public class ExpiracaoSinalJob {

    private static final Logger LOG = LoggerFactory.getLogger(ExpiracaoSinalJob.class);

    private final ServicoAgenda agenda;

    public ExpiracaoSinalJob(ServicoAgenda agenda) {
        this.agenda = agenda;
    }

    @Scheduled(fixedDelayString = "PT30S", initialDelayString = "PT10S")
    public void expirar() {
        int expirados = agenda.expirarSinaisVencidos();
        if (expirados > 0) {
            LOG.info("{} agendamento(s) expirado(s) sem pagamento do sinal", expirados);
        }
    }
}

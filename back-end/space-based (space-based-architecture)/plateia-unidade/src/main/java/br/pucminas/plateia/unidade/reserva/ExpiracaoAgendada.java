package br.pucminas.plateia.unidade.reserva;

import br.pucminas.plateia.unidade.grade.Grade;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Section 9.3: the map TTL is not a business trigger. Every 5 seconds each unit sweeps only the reservations of the
 * partitions it owns, so a seat goes back to stock at most 5 seconds after the deadline.
 */
public class ExpiracaoAgendada {

    private static final Logger LOG = LoggerFactory.getLogger(ExpiracaoAgendada.class);

    private final Grade grade;
    private final ServicoReserva reservas;

    public ExpiracaoAgendada(Grade grade, ServicoReserva reservas) {
        this.grade = grade;
        this.reservas = reservas;
    }

    @Scheduled(fixedDelayString = "${plateia.reserva.intervalo-expiracao:5s}")
    public void executar() {
        if (!grade.pronta()) {
            return;
        }
        try {
            int expiradas = reservas.expirarVencidasLocais();
            if (expiradas > 0) {
                LOG.info("{} reservas expiradas e devolvidas ao estoque", expiradas);
            }
        } catch (RuntimeException e) {
            LOG.warn("Falha na varredura de reservas vencidas: {}", e.getMessage());
        }
    }
}

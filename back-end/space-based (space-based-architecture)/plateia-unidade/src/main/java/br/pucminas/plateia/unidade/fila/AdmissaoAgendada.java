package br.pucminas.plateia.unidade.fila;

import br.pucminas.plateia.modelo.Show;
import br.pucminas.plateia.unidade.grade.Grade;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Every unit ticks every second, but only the owner of a show key works on that show. When that unit falls, the
 * partition moves and the new owner takes over on the next tick, with no election.
 */
public class AdmissaoAgendada {

    private static final Logger LOG = LoggerFactory.getLogger(AdmissaoAgendada.class);

    private final Grade grade;
    private final ServicoFila fila;

    public AdmissaoAgendada(Grade grade, ServicoFila fila) {
        this.grade = grade;
        this.fila = fila;
    }

    @Scheduled(fixedDelayString = "${plateia.fila.intervalo-admissao:1s}")
    public void executar() {
        if (!grade.pronta()) {
            return;
        }
        for (Show show : grade.shows().values()) {
            if (grade.donoDaChave(show.showId())) {
                try {
                    fila.avancar(show);
                } catch (RuntimeException e) {
                    LOG.warn("Falha ao avançar a fila de {}: {}", show.showId(), e.getMessage());
                }
            }
        }
    }
}

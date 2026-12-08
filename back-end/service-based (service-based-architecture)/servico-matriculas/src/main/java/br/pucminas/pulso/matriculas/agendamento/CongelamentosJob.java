package br.pucminas.pulso.matriculas.agendamento;

import br.pucminas.pulso.matriculas.negocio.Hoje;
import br.pucminas.pulso.matriculas.negocio.ServicoCongelamento;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Starts and ends freezes right after midnight (RN04). */
@Component
public class CongelamentosJob {

    private final ServicoCongelamento servicoCongelamento;
    private final Hoje hoje;

    public CongelamentosJob(ServicoCongelamento servicoCongelamento, Hoje hoje) {
        this.servicoCongelamento = servicoCongelamento;
        this.hoje = hoje;
    }

    @Scheduled(cron = "${pulso.agendamento.congelamentos-cron:0 5 0 * * *}", zone = "${pulso.fuso-horario}")
    public void executar() {
        servicoCongelamento.atualizarSituacoes(hoje.data());
    }
}

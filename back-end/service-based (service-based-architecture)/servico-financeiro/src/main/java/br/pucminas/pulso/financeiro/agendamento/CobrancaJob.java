package br.pucminas.pulso.financeiro.agendamento;

import br.pucminas.pulso.financeiro.negocio.Relogio;
import br.pucminas.pulso.financeiro.negocio.ServicoBloqueio;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Daily run after midnight: marks late fees and applies RN19 blocks. */
@Component
public class CobrancaJob {

    private final ServicoBloqueio bloqueio;
    private final Relogio relogio;

    public CobrancaJob(ServicoBloqueio bloqueio, Relogio relogio) {
        this.bloqueio = bloqueio;
        this.relogio = relogio;
    }

    @Scheduled(cron = "${pulso.agendamento.cobranca-cron:0 10 0 * * *}", zone = "${pulso.fuso-horario}")
    public void executar() {
        bloqueio.avaliarAtrasos(relogio.hoje(), relogio.agora());
    }
}

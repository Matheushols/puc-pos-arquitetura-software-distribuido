package br.pucminas.pulso.aulas.agendamento;

import br.pucminas.pulso.aulas.negocio.Relogio;
import br.pucminas.pulso.aulas.negocio.ServicoFechamento;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Every minute: expires waiting lists of classes that started and records absences of classes that ended. */
@Component
public class FechamentoAulasJob {

    private final ServicoFechamento fechamento;
    private final Relogio relogio;

    public FechamentoAulasJob(ServicoFechamento fechamento, Relogio relogio) {
        this.fechamento = fechamento;
        this.relogio = relogio;
    }

    @Scheduled(fixedDelayString = "${pulso.aulas.fechamento-ms}")
    public void executar() {
        fechamento.fechar(relogio.agora());
    }
}

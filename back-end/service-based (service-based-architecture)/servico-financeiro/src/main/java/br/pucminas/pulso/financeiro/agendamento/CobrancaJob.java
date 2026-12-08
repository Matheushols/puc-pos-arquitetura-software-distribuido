package br.pucminas.pulso.financeiro.agendamento;

import br.pucminas.pulso.financeiro.negocio.Relogio;
import br.pucminas.pulso.financeiro.negocio.ServicoBloqueio;
import br.pucminas.pulso.financeiro.negocio.ServicoGeracao;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Daily run after midnight: creates the next fees, then marks late ones and applies RN19 blocks. */
@Component
public class CobrancaJob {

    private final ServicoGeracao geracao;
    private final ServicoBloqueio bloqueio;
    private final Relogio relogio;

    public CobrancaJob(ServicoGeracao geracao, ServicoBloqueio bloqueio, Relogio relogio) {
        this.geracao = geracao;
        this.bloqueio = bloqueio;
        this.relogio = relogio;
    }

    @Scheduled(cron = "${pulso.agendamento.cobranca-cron:0 10 0 * * *}", zone = "${pulso.fuso-horario}")
    public void executar() {
        geracao.gerarProximas(relogio.hoje());
        bloqueio.avaliarAtrasos(relogio.hoje(), relogio.agora());
    }
}

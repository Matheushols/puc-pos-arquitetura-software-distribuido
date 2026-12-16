package br.pucminas.hospeda.plataforma;

import br.pucminas.hospeda.negocio.TarefasDiarias;
import br.pucminas.hospeda.webhooks.DespachanteWebhooks;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Runs the dispatcher and the daily jobs. Tests turn it off and call them by hand, with the clock frozen. */
@Component
@ConditionalOnProperty(name = "hospeda.agendador.ativo", havingValue = "true", matchIfMissing = true)
class Agendador {

    private final DespachanteWebhooks despachante;
    private final TarefasDiarias tarefas;

    Agendador(DespachanteWebhooks despachante, TarefasDiarias tarefas) {
        this.despachante = despachante;
        this.tarefas = tarefas;
    }

    @Scheduled(fixedDelayString = "${hospeda.webhooks.intervalo:1s}")
    void despacharWebhooks() {
        despachante.despacharPendentes();
    }

    @Scheduled(cron = "0 0 * * * *")
    void limparChavesDeIdempotencia() {
        tarefas.apagarChavesExpiradas();
    }

    @Scheduled(cron = "0 5 0 * * *", zone = "${hospeda.fuso:America/Sao_Paulo}")
    void tarefasDoDia() {
        tarefas.marcarNoShows();
        tarefas.apagarDadosPessoaisAntigos();
    }
}

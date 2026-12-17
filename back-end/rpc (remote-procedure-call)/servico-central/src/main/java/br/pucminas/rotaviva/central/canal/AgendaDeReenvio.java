package br.pucminas.rotaviva.central.canal;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Checks the orders without confirmation every few seconds (tests call the check by hand). */
@Component
@ConditionalOnProperty(name = "rotaviva.central.agendar-reenvio", havingValue = "true", matchIfMissing = true)
class AgendaDeReenvio {

    private final EntregaDeOrdens entrega;

    AgendaDeReenvio(EntregaDeOrdens entrega) {
        this.entrega = entrega;
    }

    @Scheduled(fixedDelayString = "${rotaviva.central.verificacao-a-cada:10s}")
    void verificar() {
        entrega.verificarSemConfirmacao();
    }
}

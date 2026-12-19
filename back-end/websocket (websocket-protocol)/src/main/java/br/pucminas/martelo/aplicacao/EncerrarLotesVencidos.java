package br.pucminas.martelo.aplicacao;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** RF11: every instance looks for expired lots, and SKIP LOCKED gives each one to a single instance. */
@Component
public class EncerrarLotesVencidos {

    private final EncerrarLote encerrarLote;

    EncerrarLotesVencidos(EncerrarLote encerrarLote) {
        this.encerrarLote = encerrarLote;
    }

    @Scheduled(fixedDelayString = "${martelo.pregao.busca-de-vencidos:200ms}")
    public void executar() {
        while (encerrarLote.encerrarProximoVencido()) {
            Thread.onSpinWait();
        }
    }
}

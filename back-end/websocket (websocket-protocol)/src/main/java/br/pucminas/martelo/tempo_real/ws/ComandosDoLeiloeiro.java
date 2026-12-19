package br.pucminas.martelo.tempo_real.ws;

import org.springframework.stereotype.Component;

import br.pucminas.martelo.aplicacao.AbrirLote;
import br.pucminas.martelo.aplicacao.EncerrarLote;
import br.pucminas.martelo.aplicacao.PausarLote;
import br.pucminas.martelo.tempo_real.protocolo.MensagemCliente;

/** RF10. The answer is the public event itself. */
@Component
class ComandosDoLeiloeiro {

    private final AbrirLote abrirLote;
    private final PausarLote pausarLote;
    private final EncerrarLote encerrarLote;

    ComandosDoLeiloeiro(AbrirLote abrirLote, PausarLote pausarLote, EncerrarLote encerrarLote) {
        this.abrirLote = abrirLote;
        this.pausarLote = pausarLote;
        this.encerrarLote = encerrarLote;
    }

    void executar(MensagemCliente.Conduzir pedido) {
        switch (pedido.comando()) {
            case ABRIR_LOTE -> abrirLote.executar(pedido.leilao(), pedido.lote());
            case PAUSAR_LOTE -> pausarLote.pausar(pedido.leilao(), pedido.lote());
            case RETOMAR_LOTE -> pausarLote.retomar(pedido.leilao(), pedido.lote());
            case ENCERRAR_LOTE -> encerrarLote.executar(pedido.leilao(), pedido.lote());
        }
    }
}

package br.pucminas.largada.pagamentos.eventos;

import br.pucminas.largada.pagamentos.Cobrancas;
import br.pucminas.largada.plataforma.eventos.Eventos;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
class Ouvintes {

    private final Eventos eventos;
    private final Cobrancas cobrancas;

    Ouvintes(Eventos eventos, Cobrancas cobrancas) {
        this.eventos = eventos;
        this.cobrancas = cobrancas;
    }

    record EstornoSolicitado(UUID inscricaoId, String motivo) {
    }

    /** A cancellation or a payment that arrived too late. The gateway receives a key, so a repeat is harmless. */
    @EventListener(ApplicationReadyEvent.class)
    void assinar() {
        eventos.assinar(Eventos.FLUXO_EVENTOS, "pagamentos-estornos", "eventos.inscricao.estorno-solicitado",
                mensagem -> cobrancas.estornar(mensagem.dados(EstornoSolicitado.class).inscricaoId()));
    }
}

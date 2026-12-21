package br.pucminas.largada.inscricoes.eventos;

import br.pucminas.largada.inscricoes.aplicacao.Inscricoes;
import br.pucminas.largada.inscricoes.dados.Provas;
import br.pucminas.largada.plataforma.eventos.Eventos;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** What this service reads from the others. A message is acknowledged only after its transaction commits. */
@Component
class Ouvintes {

    private final Eventos eventos;
    private final Provas provas;
    private final Inscricoes inscricoes;
    private final TransactionTemplate transacao;

    Ouvintes(Eventos eventos, Provas provas, Inscricoes inscricoes, TransactionTemplate transacao) {
        this.eventos = eventos;
        this.provas = provas;
        this.inscricoes = inscricoes;
        this.transacao = transacao;
    }

    @EventListener(ApplicationReadyEvent.class)
    void assinar() {
        eventos.assinar(Eventos.FLUXO_EVENTOS, "inscricoes-provas", "eventos.prova.publicada", mensagem -> {
            Provas.Copia prova = mensagem.dados(Provas.Copia.class);
            transacao.executeWithoutResult(estado -> provas.guardar(prova));
        });
        eventos.assinar(Eventos.FLUXO_EVENTOS, "inscricoes-pagamentos", "eventos.pagamento.confirmado",
                mensagem -> inscricoes.confirmarPagamento(mensagem.dados(Inscricoes.PagamentoConfirmado.class)));
    }
}

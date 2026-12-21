package br.pucminas.largada.resultados.eventos;

import br.pucminas.largada.cronometragem.dados.BancoDaCronometragem;
import br.pucminas.largada.cronometragem.dados.Participante;
import br.pucminas.largada.cronometragem.regras.Ponto;
import br.pucminas.largada.plataforma.eventos.Eventos;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * The timing context learns races and runners here, and not in the processor: the processor is at zero most of the
 * time, and the chips have to be known before the first reading.
 */
@Component
class Ouvintes {

    private final Eventos eventos;
    private final BancoDaCronometragem banco;
    private final TransactionTemplate transacao;

    Ouvintes(Eventos eventos, BancoDaCronometragem banco, TransactionTemplate transacao) {
        this.eventos = eventos;
        this.banco = banco;
        this.transacao = transacao;
    }

    record ProvaPublicada(UUID id, String nome, String cidade, Instant largada, List<Ponto> pontos) {
    }

    record InscricaoConfirmada(UUID inscricaoId, UUID provaId, int numeroPeito, String chip, String categoria,
                               String nomeCifrado, boolean nomePublico) {
    }

    record InscricaoCancelada(UUID inscricaoId) {
    }

    @EventListener(ApplicationReadyEvent.class)
    void assinar() {
        eventos.assinar(Eventos.FLUXO_EVENTOS, "resultados-provas", "eventos.prova.publicada", mensagem -> {
            ProvaPublicada p = mensagem.dados(ProvaPublicada.class);
            transacao.executeWithoutResult(e -> banco.guardarProva(p.id(), p.nome(), p.cidade(), p.largada(), p.pontos()));
        });
        eventos.assinar(Eventos.FLUXO_EVENTOS, "resultados-inscricoes", "eventos.inscricao.*", mensagem -> {
            if (mensagem.assunto().endsWith(".confirmada")) {
                InscricaoConfirmada i = mensagem.dados(InscricaoConfirmada.class);
                banco.guardarParticipante(new Participante(i.inscricaoId(), i.provaId(), i.numeroPeito(), i.chip(),
                        i.categoria(), i.nomeCifrado(), i.nomePublico()));
            } else if (mensagem.assunto().endsWith(".cancelada")) {
                banco.removerParticipante(mensagem.dados(InscricaoCancelada.class).inscricaoId());
            }
        });
    }
}

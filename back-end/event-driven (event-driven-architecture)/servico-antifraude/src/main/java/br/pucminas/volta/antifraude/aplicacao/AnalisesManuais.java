package br.pucminas.volta.antifraude.aplicacao;

import br.pucminas.volta.antifraude.dominio.Avaliacao;
import br.pucminas.volta.antifraude.dominio.StatusAnalise;
import br.pucminas.volta.antifraude.persistencia.AvaliacaoRepository;
import br.pucminas.volta.eventos.Causa;
import br.pucminas.volta.mensageria.publicacao.Publicador;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

/** RF05: the analyst's queue and decision. The decision is published as {@code AnaliseConcluida}. */
@Service
public class AnalisesManuais {

    private final AvaliacaoRepository avaliacoes;
    private final Publicador publicador;
    private final Clock relogio;

    public AnalisesManuais(AvaliacaoRepository avaliacoes, Publicador publicador, Clock relogio) {
        this.avaliacoes = avaliacoes;
        this.publicador = publicador;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public List<Avaliacao> fila(StatusAnalise status) {
        return avaliacoes.findByStatusAnaliseOrderByAvaliadaEm(status);
    }

    @Transactional
    public Avaliacao decidir(UUID compraId, boolean aprovada, String analista) {
        Avaliacao avaliacao = avaliacoes.findById(compraId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Compra " + compraId + " não foi avaliada."));
        publicador.publicar(avaliacao.concluirAnalise(aprovada, analista, relogio.instant()),
                Causa.daCorrelacao(avaliacao.correlacaoId()));
        return avaliacao;
    }
}

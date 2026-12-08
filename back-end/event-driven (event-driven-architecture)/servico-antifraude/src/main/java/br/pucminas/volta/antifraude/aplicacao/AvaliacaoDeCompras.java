package br.pucminas.volta.antifraude.aplicacao;

import br.pucminas.volta.antifraude.dominio.Avaliacao;
import br.pucminas.volta.antifraude.dominio.AvaliadorDeFraude;
import br.pucminas.volta.antifraude.dominio.CompraEmAvaliacao;
import br.pucminas.volta.antifraude.dominio.Historico;
import br.pucminas.volta.antifraude.persistencia.AvaliacaoRepository;
import br.pucminas.volta.antifraude.persistencia.ResumoDoUsuario;
import br.pucminas.volta.eventos.Causa;
import br.pucminas.volta.eventos.Envelope;
import br.pucminas.volta.eventos.compras.CompraRegistrada;
import br.pucminas.volta.mensageria.publicacao.Publicador;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;

/** RF04: reacts to {@code CompraRegistrada}, applies the rules and publishes {@code CompraAvaliada}. */
@Service
public class AvaliacaoDeCompras {

    private final AvaliacaoRepository avaliacoes;
    private final JanelaDeCompras janela;
    private final Publicador publicador;
    private final Clock relogio;
    private final AvaliadorDeFraude avaliador = AvaliadorDeFraude.padrao();

    public AvaliacaoDeCompras(AvaliacaoRepository avaliacoes, JanelaDeCompras janela, Publicador publicador,
                              Clock relogio) {
        this.avaliacoes = avaliacoes;
        this.janela = janela;
        this.publicador = publicador;
        this.relogio = relogio;
    }

    /** Runs inside the consumer transaction (section 10.2). */
    public void avaliar(Envelope<CompraRegistrada> evento) {
        CompraRegistrada registrada = evento.dados();
        if (avaliacoes.existsById(registrada.compraId())) {
            return;
        }
        CompraEmAvaliacao compra = new CompraEmAvaliacao(registrada.compraId(), registrada.usuarioId(),
                registrada.valor(), registrada.compradoEm());
        Historico historico = historico(compra);
        Avaliacao avaliacao = avaliacoes.save(new Avaliacao(compra, avaliador.avaliar(compra, historico),
                relogio.instant(), evento.correlacaoId()));
        publicador.publicar(avaliacao.avaliada(), Causa.de(evento));
    }

    private Historico historico(CompraEmAvaliacao compra) {
        ResumoDoUsuario anteriores = avaliacoes.resumir(compra.usuarioId());
        BigDecimal media = anteriores.quantidade() == 0 ? BigDecimal.ZERO
                : anteriores.soma().divide(BigDecimal.valueOf(anteriores.quantidade()), 10, RoundingMode.HALF_UP);
        return new Historico(janela.contar(compra), anteriores.quantidade(), media);
    }
}

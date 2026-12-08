package br.pucminas.volta.antifraude.aplicacao;

import br.pucminas.volta.antifraude.dominio.Avaliacao;
import br.pucminas.volta.antifraude.dominio.CompraEmAvaliacao;
import br.pucminas.volta.antifraude.persistencia.AvaliacaoRepository;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

/**
 * RN08, rule 1, counted in the database: the purchases of the user evaluated in (t - 60 min, t], where t is the time
 * of the purchase being evaluated. Without Redis every evaluation pays this query.
 */
@Component
public class JanelaDeCompras {

    static final Duration JANELA = Duration.ofMinutes(60);

    private final AvaliacaoRepository avaliacoes;

    public JanelaDeCompras(AvaliacaoRepository avaliacoes) {
        this.avaliacoes = avaliacoes;
    }

    /** @return purchases of the user in the window that ends at this purchase, this one included */
    public long contar(CompraEmAvaliacao compra) {
        Instant fim = compra.compradaEm();
        return avaliacoes.naJanela(compra.usuarioId(), fim.minus(JANELA), fim).stream()
                .map(Avaliacao::compraId)
                .filter(id -> !id.equals(compra.compraId()))
                .count() + 1;
    }
}

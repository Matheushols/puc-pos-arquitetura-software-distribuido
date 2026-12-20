package br.pucminas.martelo.aplicacao.portas;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import br.pucminas.martelo.aplicacao.HabilitacaoDoComprador;
import br.pucminas.martelo.dominio.Habilitacao;

public interface Habilitacoes {

    /** Does nothing when the buyer had already asked. */
    void incluir(Habilitacao habilitacao);

    void decidir(Habilitacao habilitacao, String decididaPor);

    /** Every approval of this buyer goes back to the operator, in all auctions. The other statuses stay. */
    void devolverParaAnalise(UUID compradorId);

    void comprometer(Habilitacao habilitacao);

    Optional<Habilitacao> buscar(UUID compradorId, UUID leilaoId);

    Optional<Habilitacao> travar(UUID compradorId, UUID leilaoId);

    List<HabilitacaoDoComprador> doLeilao(UUID leilaoId);
}

package br.pucminas.martelo.aplicacao.portas;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import br.pucminas.martelo.dominio.Leilao;

public interface Leiloes {

    void incluir(Leilao leilao);

    void atualizar(Leilao leilao);

    Optional<Leilao> porCodigo(String codigo);

    /** Whoever opens a lot holds the auction, so two lots never open at the same time. */
    Optional<Leilao> travar(String codigo);

    List<Leilao> todos();

    /** Removes who bought and who bid from auctions that started before the given instant. */
    int anonimizarAntesDe(Instant limite);
}

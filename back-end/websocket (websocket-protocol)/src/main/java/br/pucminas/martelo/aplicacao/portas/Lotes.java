package br.pucminas.martelo.aplicacao.portas;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import br.pucminas.martelo.dominio.Lote;

public interface Lotes {

    /** False when the auction already has a lot with that number. */
    boolean incluir(Lote lote);

    void atualizar(Lote lote);

    /** Section 9.2: SELECT ... FOR UPDATE. One bid at a time in each lot, whatever the instance. */
    Optional<Lote> travar(String leilao, int numero);

    /** Section 9.4: the next expired lot that no other instance is already closing. */
    Optional<Lote> travarVencido(Instant agora);

    List<Lote> doLeilao(UUID leilaoId);

    boolean algumEmPregao(UUID leilaoId);

    /** Last sequence of every lot of the given auctions: code, lot number, sequence. */
    Map<String, Map<Integer, Long>> sequencias(Collection<String> leiloes);
}

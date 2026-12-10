package br.pucminas.plateia.modelo;

import java.io.Serializable;
import java.time.Instant;

/** One person in the waiting room. Ephemeral: it never reaches the database. */
public record PosicaoFila(
        String tokenFila,
        String showId,
        String hashCpf,
        String dispositivo,
        long posicao,
        EstadoFila estado,
        Instant chegouEm,
        Instant admitidoAte) implements Serializable {

    public PosicaoFila comPosicao(long novaPosicao) {
        return new PosicaoFila(tokenFila, showId, hashCpf, dispositivo, novaPosicao, EstadoFila.AGUARDANDO,
                chegouEm, null);
    }

    public PosicaoFila admitir(Instant ate) {
        return new PosicaoFila(tokenFila, showId, hashCpf, dispositivo, posicao, EstadoFila.ADMITIDO, chegouEm, ate);
    }

    public PosicaoFila comEstado(EstadoFila novo) {
        return new PosicaoFila(tokenFila, showId, hashCpf, dispositivo, posicao, novo, chegouEm, admitidoAte);
    }
}

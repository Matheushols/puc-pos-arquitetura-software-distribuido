package br.pucminas.largada.cronometragem.dados;

import br.pucminas.largada.cronometragem.regras.Ponto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ProvaCronometrada(UUID id, String nome, String cidade, Instant largada, Instant tiro,
                                Instant oficializadaEm, List<Ponto> pontos) {

    /** The gun of the timer, or the scheduled start while there is none. */
    public Instant inicio() {
        return tiro != null ? tiro : largada;
    }

    public boolean oficializada() {
        return oficializadaEm != null;
    }

    public int distanciaM() {
        return pontos.getLast().distanciaM();
    }
}

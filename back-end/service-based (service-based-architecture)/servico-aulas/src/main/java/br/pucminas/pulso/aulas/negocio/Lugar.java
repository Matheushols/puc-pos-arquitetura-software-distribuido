package br.pucminas.pulso.aulas.negocio;

import br.pucminas.pulso.aulas.dominio.StatusReserva;

/** Where a new reservation goes: a confirmed spot or a position in the waiting list. */
public record Lugar(StatusReserva status, Integer posicaoFila) {

    static Lugar vaga() {
        return new Lugar(StatusReserva.CONFIRMADA, null);
    }

    static Lugar fila(int posicao) {
        return new Lugar(StatusReserva.EM_FILA, posicao);
    }
}

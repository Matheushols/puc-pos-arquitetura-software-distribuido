package br.pucminas.garagem.precos.fipe;

import java.util.Optional;

/** Outcome for one model, so that one failure does not take down the other ads of the same batch. */
public sealed interface ConsultaFipe {

    /** @param valor empty when the table does not have the model */
    record Respondida(Optional<ValorFipe> valor) implements ConsultaFipe {
    }

    record Falhou() implements ConsultaFipe {
    }
}

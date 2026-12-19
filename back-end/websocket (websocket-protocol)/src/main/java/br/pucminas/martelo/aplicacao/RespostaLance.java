package br.pucminas.martelo.aplicacao;

import br.pucminas.martelo.dominio.ResultadoLance;

public sealed interface RespostaLance {

    /** The event reaches the buyer the same way as everybody else: through the channel. */
    record Aceito(EventoPublicado evento) implements RespostaLance {
    }

    record Recusado(int lote, String idCliente, ResultadoLance.Recusado recusa) implements RespostaLance {
    }

    /** This bid had already been accepted before the connection dropped. */
    record JaAceito(EventoPublicado evento) implements RespostaLance {
    }
}

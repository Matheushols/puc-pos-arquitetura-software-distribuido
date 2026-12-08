package br.pucminas.volta.eventos.compras;

import br.pucminas.volta.eventos.Evento;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** The store confirmed the purchase, or 90 days passed without a decision (RN03, {@code automatica}). */
public record CompraConfirmada(UUID compraId, UUID usuarioId, BigDecimal valor, Instant confirmadaEm, boolean automatica) implements Evento {

    @Override
    public UUID chave() {
        return usuarioId;
    }
}

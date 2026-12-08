package br.pucminas.volta.eventos.cashback;

import br.pucminas.volta.eventos.Evento;

import java.math.BigDecimal;
import java.util.UUID;

/** The purchase was cancelled or rejected: the pending cashback is reversed. */
public record CashbackEstornado(UUID cashbackId, UUID compraId, UUID usuarioId, BigDecimal valor) implements Evento {

    @Override
    public UUID chave() {
        return usuarioId;
    }
}

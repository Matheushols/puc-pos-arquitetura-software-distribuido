package br.pucminas.volta.eventos.cashback;

import br.pucminas.volta.eventos.Evento;

import java.math.BigDecimal;
import java.util.UUID;

/** The cashback of a purchase was calculated and is pending. */
public record CashbackPendenteCriado(UUID cashbackId, UUID compraId, UUID usuarioId, BigDecimal valor) implements Evento {

    @Override
    public UUID chave() {
        return usuarioId;
    }
}

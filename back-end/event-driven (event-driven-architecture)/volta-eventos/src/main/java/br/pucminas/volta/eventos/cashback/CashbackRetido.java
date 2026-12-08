package br.pucminas.volta.eventos.cashback;

import br.pucminas.volta.eventos.Evento;

import java.math.BigDecimal;
import java.util.UUID;

/** The cashback is held because the purchase looks like fraud. */
public record CashbackRetido(UUID cashbackId, UUID compraId, UUID usuarioId, BigDecimal valor) implements Evento {

    @Override
    public UUID chave() {
        return usuarioId;
    }
}

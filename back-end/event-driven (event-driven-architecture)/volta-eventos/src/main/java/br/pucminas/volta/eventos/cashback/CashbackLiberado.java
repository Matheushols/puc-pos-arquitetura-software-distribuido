package br.pucminas.volta.eventos.cashback;

import br.pucminas.volta.eventos.Evento;

import java.math.BigDecimal;
import java.util.UUID;

/** The purchase is confirmed and approved: the cashback can be withdrawn. */
public record CashbackLiberado(UUID cashbackId, UUID compraId, UUID usuarioId, BigDecimal valor) implements Evento {

    @Override
    public UUID chave() {
        return usuarioId;
    }
}

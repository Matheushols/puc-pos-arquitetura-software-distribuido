package br.pucminas.volta.eventos.carteira;

import br.pucminas.volta.eventos.Evento;

import java.math.BigDecimal;
import java.util.UUID;

/** The PIX provider paid the withdrawal. */
public record SaquePago(UUID saqueId, UUID usuarioId, BigDecimal valor) implements Evento {

    @Override
    public UUID chave() {
        return usuarioId;
    }
}

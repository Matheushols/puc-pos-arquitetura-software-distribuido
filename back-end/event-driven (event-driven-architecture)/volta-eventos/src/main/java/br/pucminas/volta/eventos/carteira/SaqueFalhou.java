package br.pucminas.volta.eventos.carteira;

import br.pucminas.volta.eventos.Evento;

import java.math.BigDecimal;
import java.util.UUID;

/** The PIX provider could not pay: the amount went back to the available balance. */
public record SaqueFalhou(UUID saqueId, UUID usuarioId, BigDecimal valor, String motivo) implements Evento {

    @Override
    public UUID chave() {
        return usuarioId;
    }
}

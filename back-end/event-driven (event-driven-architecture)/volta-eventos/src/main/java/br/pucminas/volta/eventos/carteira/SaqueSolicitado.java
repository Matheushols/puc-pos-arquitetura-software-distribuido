package br.pucminas.volta.eventos.carteira;

import br.pucminas.volta.eventos.Evento;

import java.math.BigDecimal;
import java.util.UUID;

/** A PIX withdrawal was accepted and its amount left the available balance. */
public record SaqueSolicitado(UUID saqueId, UUID usuarioId, BigDecimal valor) implements Evento {

    @Override
    public UUID chave() {
        return usuarioId;
    }
}

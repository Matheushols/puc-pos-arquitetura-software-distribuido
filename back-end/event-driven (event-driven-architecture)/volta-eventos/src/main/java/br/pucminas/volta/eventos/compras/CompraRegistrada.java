package br.pucminas.volta.eventos.compras;

import br.pucminas.volta.eventos.Evento;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** A store reported a purchase. {@code percentualLoja} is a percentage (6.00 means 6%). */
public record CompraRegistrada(UUID compraId, UUID usuarioId, UUID lojaId, String pedidoLoja, BigDecimal valor,
                               BigDecimal percentualLoja, BigDecimal tetoLoja, Instant compradoEm) implements Evento {

    @Override
    public UUID chave() {
        return usuarioId;
    }
}

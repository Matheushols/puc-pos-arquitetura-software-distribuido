package br.pucminas.volta.eventos.compras;

import br.pucminas.volta.eventos.Evento;

import java.util.UUID;

/** The store cancelled the purchase, usually because the product was returned. */
public record CompraCancelada(UUID compraId, UUID usuarioId, String motivo) implements Evento {

    @Override
    public UUID chave() {
        return usuarioId;
    }
}

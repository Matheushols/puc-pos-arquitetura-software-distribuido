package br.pucminas.balcao.estoque.eventos;

import java.util.List;
import java.util.UUID;

/** The events of {@code balcao.estoque} (contratos/asyncapi/estoque.yaml). */
public final class Publicados {

    private Publicados() {
    }

    public record EstoqueReservado(UUID pedidoId, int lojaId) {
    }

    public record EstoqueIndisponivel(UUID pedidoId, int lojaId, List<String> skus) {
    }

    public record ReservaEmRisco(UUID pedidoId, int lojaId, String sku, int fisico) {
    }
}

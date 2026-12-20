package br.pucminas.balcao.lojas.eventos;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** The events of {@code balcao.lojas} (contratos/asyncapi/lojas.yaml). */
public final class Publicados {

    private Publicados() {
    }

    public record PedidoEmSeparacao(UUID pedidoId, int lojaId, Instant prazo) {
    }

    public record PedidoProntoParaRetirada(UUID pedidoId, int lojaId, Instant prontoEm) {
    }

    public record ItemSemProduto(UUID pedidoId, int lojaId, String sku) {
    }

    /** {@code comprovante} exists only for the orders paid at the till (RN03). */
    public record PedidoRetirado(UUID pedidoId, int lojaId, List<Item> itensRetirados, List<String> itensSemReceita,
                                 boolean descontoPendente, String comprovante, Instant retiradoEm) {

        public record Item(String sku, int quantidade) {
        }
    }

    public record PedidoExpirado(UUID pedidoId, int lojaId) {
    }

    public record PedidoCancelado(UUID pedidoId, int lojaId, String motivo) {
    }

    public record PedidoDevolvido(UUID pedidoId, int lojaId) {
    }
}

package br.pucminas.balcao.pagamentos.eventos;

import java.math.BigDecimal;
import java.util.UUID;

/** The events of {@code balcao.pagamentos} (contratos/asyncapi/pagamentos.yaml). */
public final class Publicados {

    private Publicados() {
    }

    public record PagamentoPreAutorizado(UUID pedidoId, BigDecimal valor) {
    }

    /** RN03: nothing was charged; the store receives after checking the prescription. */
    public record PagamentoNaRetirada(UUID pedidoId, BigDecimal valor) {
    }

    public record PagamentoRecusado(UUID pedidoId) {
    }

    public record PagamentoCapturado(UUID pedidoId, BigDecimal valor, BigDecimal liberado, boolean descontoPendente,
                                     String comprovante) {
    }

    public record PagamentoCancelado(UUID pedidoId, BigDecimal valor) {
    }

    public record PagamentoEstornado(UUID pedidoId, BigDecimal valor) {
    }
}

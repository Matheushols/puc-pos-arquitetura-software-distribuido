package br.pucminas.trilha.assinaturas.api;

import jakarta.validation.constraints.Size;

/**
 * Optional card for the simulated gateway. In production this would be the token of the gateway's own card form:
 * the Trilha never receives the card number (PCI DSS).
 */
public record PedidoDePagamento(@Size(max = 40) String cartao, @Size(max = 80) String cursoId) {

    static String cartao(PedidoDePagamento pedido) {
        return pedido == null ? null : pedido.cartao();
    }
}

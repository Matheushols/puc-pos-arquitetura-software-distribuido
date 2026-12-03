package br.pucminas.rango.presentation.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Body of both the quote and the order. It has no price, fee, discount or total fields on purpose:
 * the server computes them (RN08), and any such field sent by the client is ignored.
 */
public record CriarPedidoRequest(
        @NotNull Long clienteId,
        @NotNull Long restauranteId,
        @NotNull Long enderecoId,
        @NotEmpty @Size(max = 50) List<@Valid @NotNull ItemPedidoRequest> itens,
        @Size(max = 30) String cupom,
        @NotNull @Valid PagamentoRequest pagamento) {
}

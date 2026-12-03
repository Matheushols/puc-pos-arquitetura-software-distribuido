package br.pucminas.rango.presentation.dto;

import br.pucminas.rango.model.FormaPagamento;
import br.pucminas.rango.model.StatusPedido;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record PedidoResponse(
        Long id,
        StatusPedido status,
        RestauranteRefResponse restaurante,
        String enderecoEntrega,
        BigDecimal distanciaKm,
        List<Item> itens,
        Valores valores,
        String cupom,
        Pagamento pagamento,
        String motivoCancelamento,
        Instant criadoEm,
        Instant entregueEm,
        List<HistoricoStatusResponse> historico) {

    public record Item(Long itemId, String nome, BigDecimal precoUnitario, int quantidade, String observacao,
                       BigDecimal totalItem) {
    }

    public record Valores(BigDecimal subtotal, BigDecimal taxaEntrega, BigDecimal desconto, BigDecimal total) {
    }

    public record Pagamento(FormaPagamento forma, BigDecimal trocoPara, BigDecimal troco) {
    }
}

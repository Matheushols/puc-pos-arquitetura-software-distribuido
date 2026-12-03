package br.pucminas.rango.business.comando;

import br.pucminas.rango.model.FormaPagamento;

import java.math.BigDecimal;
import java.util.List;

/** What the customer asks for. Prices and totals are never part of it (RN08). */
public record SolicitacaoPedido(
        Long clienteId,
        Long restauranteId,
        Long enderecoId,
        List<ItemSolicitado> itens,
        String cupom,
        FormaPagamento formaPagamento,
        BigDecimal trocoPara) {
}

package br.pucminas.rango.business;

import br.pucminas.rango.business.regras.Cotacao;

import java.math.BigDecimal;
import java.util.List;

/** Result of a simulated order: the values plus every rule that would block the real order. */
public record CotacaoPedido(Cotacao valores, BigDecimal distanciaKm, boolean restauranteAberto, List<String> avisos) {
}

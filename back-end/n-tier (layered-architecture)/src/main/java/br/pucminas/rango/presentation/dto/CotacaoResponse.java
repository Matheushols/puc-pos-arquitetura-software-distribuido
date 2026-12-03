package br.pucminas.rango.presentation.dto;

import java.math.BigDecimal;
import java.util.List;

public record CotacaoResponse(
        BigDecimal subtotal,
        BigDecimal taxaEntrega,
        BigDecimal desconto,
        BigDecimal total,
        BigDecimal distanciaKm,
        boolean restauranteAberto,
        List<String> avisos) {
}

package br.pucminas.rango.presentation.dto;

import br.pucminas.rango.model.StatusPedido;

import java.math.BigDecimal;
import java.time.Instant;

public record PedidoResumoResponse(
        Long id,
        StatusPedido status,
        RestauranteRefResponse restaurante,
        BigDecimal total,
        Instant criadoEm) {
}

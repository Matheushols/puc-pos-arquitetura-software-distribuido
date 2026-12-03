package br.pucminas.rango.presentation.dto;

import br.pucminas.rango.model.CategoriaRestaurante;

import java.math.BigDecimal;

public record RestauranteResumoResponse(
        Long id,
        String nome,
        CategoriaRestaurante categoria,
        BigDecimal distanciaKm,
        BigDecimal taxaEntrega,
        boolean aberto,
        BigDecimal notaMedia) {
}

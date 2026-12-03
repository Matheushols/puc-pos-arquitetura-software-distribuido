package br.pucminas.rango.presentation.dto;

import java.math.BigDecimal;

public record ItemCardapioResponse(
        Long id,
        String nome,
        String descricao,
        String categoria,
        BigDecimal preco,
        boolean disponivel) {
}

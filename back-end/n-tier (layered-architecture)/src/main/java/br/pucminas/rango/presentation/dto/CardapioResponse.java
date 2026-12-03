package br.pucminas.rango.presentation.dto;

import java.util.List;

public record CardapioResponse(Long restauranteId, List<Secao> secoes) {

    public record Secao(String categoria, List<ItemCardapioResponse> itens) {
    }
}

package br.pucminas.rango.presentation.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ItemPedidoRequest(
        @NotNull Long itemId,
        @NotNull @Min(1) @Max(20) Integer quantidade,
        @Size(max = 140) String observacao) {
}

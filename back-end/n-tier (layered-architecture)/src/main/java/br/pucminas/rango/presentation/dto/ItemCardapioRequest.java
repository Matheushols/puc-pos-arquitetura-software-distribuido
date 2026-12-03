package br.pucminas.rango.presentation.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ItemCardapioRequest(
        @NotBlank @Size(max = 120) String nome,
        @Size(max = 500) String descricao,
        @NotBlank @Size(max = 60) String categoria,
        @NotNull @Positive @Digits(integer = 8, fraction = 2) BigDecimal preco) {
}

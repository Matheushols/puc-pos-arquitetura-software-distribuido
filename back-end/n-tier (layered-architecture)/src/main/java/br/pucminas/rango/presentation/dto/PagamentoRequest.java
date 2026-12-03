package br.pucminas.rango.presentation.dto;

import br.pucminas.rango.model.FormaPagamento;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record PagamentoRequest(
        @NotNull FormaPagamento forma,
        @Positive @Digits(integer = 8, fraction = 2) BigDecimal trocoPara) {
}

package br.pucminas.despacha.app.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;

public record CotacaoRequest(
        @NotNull @Pattern(regexp = "\\d{5}-?\\d{3}", message = "deve ter 8 dígitos") String cepDestino,
        @NotNull @Digits(integer = 8, fraction = 2) BigDecimal valorPedido,
        @NotNull @Valid PacoteRequest pacote) {
}

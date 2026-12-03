package br.pucminas.rango.presentation.dto;

import br.pucminas.rango.model.CategoriaRestaurante;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalTime;

public record RestauranteRequest(
        @NotBlank @Size(max = 120) String nome,
        @NotBlank @Pattern(regexp = "\\d{14}", message = "deve ter 14 dígitos") String cnpj,
        @NotNull CategoriaRestaurante categoria,
        @NotNull @DecimalMin("-90") @DecimalMax("90") @Digits(integer = 3, fraction = 6) BigDecimal latitude,
        @NotNull @DecimalMin("-180") @DecimalMax("180") @Digits(integer = 3, fraction = 6) BigDecimal longitude,
        @NotNull @Positive @Digits(integer = 3, fraction = 2) BigDecimal raioEntregaKm,
        @NotNull @PositiveOrZero @Digits(integer = 8, fraction = 2) BigDecimal pedidoMinimo,
        @NotNull @PositiveOrZero @Digits(integer = 8, fraction = 2) BigDecimal taxaBase,
        @NotNull @PositiveOrZero @Digits(integer = 8, fraction = 2) BigDecimal valorPorKm,
        @NotNull LocalTime abertura,
        @NotNull LocalTime fechamento) {
}

package br.pucminas.aval.simulador.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

/** RF01: a simulation with no commitment, within the limits of RN01. */
public record PedidoSimulacao(
        @Schema(example = "10000") @NotNull @DecimalMin("1000.00") @DecimalMax("50000.00") BigDecimal valor,
        @Schema(example = "12") @Min(6) @Max(24) int prazoMeses,
        @Schema(example = "0.0349", description = "Taxa ao mês, em fração")
        @NotNull @DecimalMin(value = "0", inclusive = false) @DecimalMax("0.20") BigDecimal taxaMensal,
        @Schema(example = "2026-12-14", description = "Padrão: hoje") LocalDate dataLiberacao) {
}

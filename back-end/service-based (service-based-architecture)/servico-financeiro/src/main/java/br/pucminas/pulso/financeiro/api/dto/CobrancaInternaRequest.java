package br.pucminas.pulso.financeiro.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Internal contract with Matriculas (section 10). */
public record CobrancaInternaRequest(@NotNull Long matriculaId, @NotNull Long alunoId,
                                     @NotNull @DecimalMin("0.01") BigDecimal valor, @NotNull LocalDate vencimento) {
}

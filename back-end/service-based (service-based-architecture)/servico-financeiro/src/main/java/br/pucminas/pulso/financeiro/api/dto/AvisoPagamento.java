package br.pucminas.pulso.financeiro.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Gateway notice (section 15.4). */
public record AvisoPagamento(@NotBlank @Size(max = 80) String idExterno, @NotNull Long mensalidadeId,
                             @NotNull LocalDate pagoEm, @NotNull @DecimalMin("0.01") BigDecimal valor) {
}

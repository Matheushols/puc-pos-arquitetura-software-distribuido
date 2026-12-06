package br.pucminas.lastro.api.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Columns are 1-based. Example: {"separador": ";", "linhasIgnoradas": 1, "colunaData": 1, ...}. */
public record LayoutCsvDto(
        @NotBlank @Size(min = 1, max = 1) String separador,
        @NotNull @Min(0) Integer linhasIgnoradas,
        @NotNull @Min(1) Integer colunaData,
        @NotNull @Min(1) Integer colunaHistorico,
        @NotNull @Min(1) Integer colunaValor,
        @NotBlank @Size(max = 20) String formatoData,
        @NotBlank @Size(max = 20) String codificacao) {
}

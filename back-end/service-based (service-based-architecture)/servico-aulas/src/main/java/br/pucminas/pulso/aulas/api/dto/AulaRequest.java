package br.pucminas.pulso.aulas.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;

/** The start carries its offset, e.g. 2026-12-12T09:00:00-03:00. */
public record AulaRequest(@NotNull Long modalidadeId, @NotNull Long unidadeId, @NotBlank @Size(max = 80) String professor,
                          @NotNull OffsetDateTime inicio, @Min(1) @Max(200) int capacidade) {
}

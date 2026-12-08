package br.pucminas.pulso.matriculas.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CongelamentoRequest(@NotNull LocalDate inicio, @NotNull LocalDate fim,
                                  @NotBlank @Size(max = 200) String motivo) {
}

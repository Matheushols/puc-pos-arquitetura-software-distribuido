package br.pucminas.pulso.matriculas.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UnidadeRequest(@NotBlank @Size(max = 80) String nome, @NotBlank @Size(max = 80) String cidade,
                             @Size(max = 40) String fusoHorario) {
}

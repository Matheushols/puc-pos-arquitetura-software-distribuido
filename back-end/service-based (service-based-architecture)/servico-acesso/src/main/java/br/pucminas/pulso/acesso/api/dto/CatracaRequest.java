package br.pucminas.pulso.acesso.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CatracaRequest(@NotNull Long unidadeId, @NotBlank @Size(max = 40) String identificador) {
}

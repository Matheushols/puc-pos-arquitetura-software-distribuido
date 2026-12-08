package br.pucminas.pulso.aulas.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ModalidadeRequest(@NotBlank @Size(max = 60) String nome, @Min(10) @Max(240) int duracaoMin) {
}

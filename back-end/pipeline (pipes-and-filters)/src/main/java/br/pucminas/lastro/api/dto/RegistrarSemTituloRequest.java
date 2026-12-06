package br.pucminas.lastro.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegistrarSemTituloRequest(@NotBlank @Size(max = 80) String categoria) {
}

package br.pucminas.hospeda.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record NovaAssinaturaDTO(@NotBlank @Size(max = 500) String url, @NotEmpty List<String> eventos) {
}

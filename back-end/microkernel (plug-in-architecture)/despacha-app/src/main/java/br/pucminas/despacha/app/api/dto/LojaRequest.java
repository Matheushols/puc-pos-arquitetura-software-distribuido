package br.pucminas.despacha.app.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record LojaRequest(
        @NotBlank @Size(max = 120) String nome,
        @NotNull @Pattern(regexp = "\\d{14}", message = "deve ter 14 dígitos") String cnpj,
        @NotNull @Pattern(regexp = "\\d{5}-?\\d{3}", message = "deve ter 8 dígitos") String cepOrigem) {
}

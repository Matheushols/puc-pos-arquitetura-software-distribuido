package br.pucminas.pulso.acesso.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VerificacaoRequest(@NotBlank @Size(max = 20) String carteirinha, @NotBlank @Size(max = 40) String catraca) {
}

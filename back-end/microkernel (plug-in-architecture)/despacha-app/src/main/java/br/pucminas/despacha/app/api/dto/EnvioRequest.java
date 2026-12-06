package br.pucminas.despacha.app.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record EnvioRequest(@NotNull Long opcaoId, @NotBlank @Size(max = 40) String numeroPedidoLoja) {
}

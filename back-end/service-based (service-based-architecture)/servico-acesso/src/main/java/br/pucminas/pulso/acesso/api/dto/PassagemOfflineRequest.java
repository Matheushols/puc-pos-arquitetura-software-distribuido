package br.pucminas.pulso.acesso.api.dto;

import br.pucminas.pulso.acesso.dominio.Motivo;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record PassagemOfflineRequest(@NotBlank @Size(max = 20) String carteirinha, @NotNull Instant ocorridaEm,
                                     boolean liberada, Motivo motivo) {
}

package br.pucminas.pulso.aulas.api.dto;

import jakarta.validation.constraints.NotNull;

public record ReservaRequest(@NotNull Long alunoId) {
}

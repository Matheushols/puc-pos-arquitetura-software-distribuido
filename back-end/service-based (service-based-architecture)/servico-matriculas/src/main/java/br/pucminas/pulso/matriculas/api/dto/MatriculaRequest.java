package br.pucminas.pulso.matriculas.api.dto;

import jakarta.validation.constraints.NotNull;

public record MatriculaRequest(@NotNull Long alunoId, @NotNull Long planoId, @NotNull Long unidadeBaseId) {
}

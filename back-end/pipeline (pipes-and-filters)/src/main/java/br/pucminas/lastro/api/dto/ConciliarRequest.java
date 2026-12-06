package br.pucminas.lastro.api.dto;

import jakarta.validation.constraints.NotNull;

public record ConciliarRequest(@NotNull Long tituloId) {
}

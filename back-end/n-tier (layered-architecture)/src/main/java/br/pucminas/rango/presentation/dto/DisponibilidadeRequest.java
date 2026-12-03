package br.pucminas.rango.presentation.dto;

import jakarta.validation.constraints.NotNull;

public record DisponibilidadeRequest(@NotNull Boolean disponivel) {
}

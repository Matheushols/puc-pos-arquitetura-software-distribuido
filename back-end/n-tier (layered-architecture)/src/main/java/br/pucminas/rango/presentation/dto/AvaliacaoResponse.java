package br.pucminas.rango.presentation.dto;

import java.time.Instant;

public record AvaliacaoResponse(Long id, Long pedidoId, int nota, String comentario, Instant criadaEm) {
}

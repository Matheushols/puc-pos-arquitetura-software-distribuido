package br.pucminas.despacha.app.api.dto;

import java.time.Instant;

/** RF10: DISPONIVEL or SUSPENSO by the circuit breaker. */
public record SaudePluginResponse(String id, String nome, String estado, int falhasSeguidas, Instant suspensoAte) {
}

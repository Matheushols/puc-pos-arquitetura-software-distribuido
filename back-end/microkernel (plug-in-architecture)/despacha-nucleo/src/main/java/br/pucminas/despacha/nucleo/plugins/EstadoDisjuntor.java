package br.pucminas.despacha.nucleo.plugins;

import java.time.Instant;

/** Snapshot of a circuit breaker for the health endpoint (RF10). */
public record EstadoDisjuntor(boolean suspenso, int falhasSeguidas, Instant suspensoAte) {
}

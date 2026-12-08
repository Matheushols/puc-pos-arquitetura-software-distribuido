package br.pucminas.pulso.catraca;

import java.time.Instant;

/** A pass decided offline, kept until the connection comes back. Same shape the Acesso service receives. */
public record PassagemGuardada(String carteirinha, Instant ocorridaEm, boolean liberada, String motivo) {
}

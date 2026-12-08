package br.pucminas.pulso.acesso.negocio;

import br.pucminas.pulso.acesso.dominio.Motivo;

import java.time.Instant;

/** A pass the turnstile decided by itself while offline. */
public record PassagemOffline(String carteirinha, Instant ocorridaEm, boolean liberada, Motivo motivo) {
}

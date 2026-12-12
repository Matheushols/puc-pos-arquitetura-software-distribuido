package br.pucminas.trilha.plataforma.outbox;

import java.util.UUID;

/** A row of an outbox (PostgreSQL table or MongoDB array) ready to go to Kafka. */
public record EventoDeSaida(UUID eventoId, String topico, String chave, String envelope, String traceparent) {
}

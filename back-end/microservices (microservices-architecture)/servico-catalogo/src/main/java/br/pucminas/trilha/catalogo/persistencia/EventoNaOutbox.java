package br.pucminas.trilha.catalogo.persistencia;

import br.pucminas.trilha.plataforma.outbox.EventoDeSaida;

import java.util.UUID;

/** An event waiting inside the course document. Ids are text, so MongoDB stores them the same way as Kafka sees them. */
record EventoNaOutbox(String eventoId, String topico, String chave, String envelope, String traceparent) {

    EventoDeSaida paraEnvio() {
        return new EventoDeSaida(UUID.fromString(eventoId), topico, chave, envelope, traceparent);
    }
}

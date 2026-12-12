package br.pucminas.trilha.catalogo.persistencia;

import org.springframework.data.annotation.Id;

import java.util.List;

/** Only the id and the outbox of a course document: what the relay reads. */
record OutboxDoCurso(@Id String id, List<EventoNaOutbox> outbox) {
}

package br.pucminas.volta.eventos;

import java.util.UUID;

/**
 * Data of a fact that already happened. Every event names the user it belongs to: that id is the
 * Kafka partition key, so all events of one user are read in order inside a topic (section 10.3).
 */
public interface Evento {

    UUID chave();
}

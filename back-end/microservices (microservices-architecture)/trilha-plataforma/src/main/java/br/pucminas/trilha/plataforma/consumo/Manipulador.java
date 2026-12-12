package br.pucminas.trilha.plataforma.consumo;

import br.pucminas.trilha.plataforma.eventos.Envelope;

/** The effect of one event type on a service. With a database, it runs in the transaction that records the event. */
@FunctionalInterface
public interface Manipulador<T> {

    void aplicar(T dados, Envelope envelope);
}

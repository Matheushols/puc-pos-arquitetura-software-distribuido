package br.pucminas.volta.mensageria.consumo;

import br.pucminas.volta.eventos.Envelope;
import br.pucminas.volta.eventos.Evento;

/** The effect of one event type on a service. It runs inside the transaction that records the event as processed. */
@FunctionalInterface
public interface Manipulador<T extends Evento> {

    void aplicar(Envelope<T> evento);
}

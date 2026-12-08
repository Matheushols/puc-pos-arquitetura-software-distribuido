package br.pucminas.volta.eventos;

import java.util.UUID;

/**
 * Where an event comes from. {@code correlacaoId} is shared by the whole chain born from one fact,
 * {@code causaId} is the event that provoked this one (null for the first event of a chain).
 */
public record Causa(UUID correlacaoId, UUID causaId) {

    /** A new chain, started by something outside the broker (a webhook, an HTTP request, a job). */
    public static Causa inicial() {
        return new Causa(UUID.randomUUID(), null);
    }

    /** A new link of an existing chain whose first event is already known (e.g. a confirmation of a purchase). */
    public static Causa daCorrelacao(UUID correlacaoId) {
        return new Causa(correlacaoId, null);
    }

    /** A reaction to an event received from the broker. */
    public static Causa de(Envelope<?> evento) {
        return new Causa(evento.correlacaoId(), evento.eventoId());
    }
}

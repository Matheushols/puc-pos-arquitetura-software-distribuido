package br.pucminas.volta.mensageria.publicacao;

import br.pucminas.volta.eventos.Causa;
import br.pucminas.volta.eventos.Envelope;
import br.pucminas.volta.eventos.Evento;
import br.pucminas.volta.mensageria.entrega.EntregaDireta;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Clock;

/**
 * Without a broker, "publishing" is calling every subscriber over HTTP once the transaction that changed the data
 * commits. The call is synchronous: whoever triggered the change waits for the whole chain of reactions.
 * <p>
 * Nothing is written before the commit, so a rollback publishes nothing. There is no outbox either: if a subscriber
 * is down when the call is made, the event is lost for it (the trade-off measured in docs/desempenho.md).
 */
@Component
public class Publicador {

    private final EntregaDireta entrega;
    private final Clock relogio;
    private final String produtor;

    public Publicador(EntregaDireta entrega, Clock relogio, @Value("${spring.application.name}") String produtor) {
        this.entrega = entrega;
        this.relogio = relogio;
        this.produtor = produtor;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public <T extends Evento> Envelope<T> publicar(T evento, Causa causa) {
        Envelope<T> envelope = Envelope.novo(evento, produtor, causa, relogio.instant());
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                entrega.entregar(envelope);
            }
        });
        return envelope;
    }
}

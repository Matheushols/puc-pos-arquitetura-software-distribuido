package br.pucminas.plantao.modelo.eventos;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * Section 11.2: the in-memory event bus. The services publish {@link EventoFila} inside their transaction, and the
 * bus delivers them only after the commit, so no screen shows a change that was rolled back. Delivery runs on its
 * own executor: the screen that acted does not wait for the others to refresh.
 */
public class BarramentoEventos {

    private static final Logger LOG = LoggerFactory.getLogger(BarramentoEventos.class);

    private final Executor entrega;
    private final List<Consumer<EventoFila>> ouvintes = new CopyOnWriteArrayList<>();

    public BarramentoEventos(Executor entrega) {
        this.entrega = entrega;
    }

    public Inscricao assinar(Consumer<EventoFila> ouvinte) {
        ouvintes.add(ouvinte);
        return () -> ouvintes.remove(ouvinte);
    }

    @TransactionalEventListener
    public void aoConfirmarTransacao(EventoFila evento) {
        publicar(evento);
    }

    /** Delivers right away, for changes that do not come from a transaction (the passage of time). */
    public void publicar(EventoFila evento) {
        for (Consumer<EventoFila> ouvinte : ouvintes) {
            entrega.execute(() -> entregar(ouvinte, evento));
        }
    }

    public int quantidadeDeOuvintes() {
        return ouvintes.size();
    }

    private static void entregar(Consumer<EventoFila> ouvinte, EventoFila evento) {
        try {
            ouvinte.accept(evento);
        } catch (RuntimeException e) {
            LOG.warn("Um ouvinte falhou ao tratar {}", evento.getClass().getSimpleName(), e);
        }
    }
}

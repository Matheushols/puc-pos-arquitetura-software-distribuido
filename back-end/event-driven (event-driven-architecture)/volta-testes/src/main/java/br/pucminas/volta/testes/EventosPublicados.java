package br.pucminas.volta.testes;

import br.pucminas.volta.eventos.Envelope;
import br.pucminas.volta.eventos.Evento;
import br.pucminas.volta.eventos.EventoIlegivelException;
import br.pucminas.volta.eventos.JsonEventos;
import org.awaitility.Awaitility;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** What the service under test delivered to its subscribers, so tests can wait for an event and count it. */
public final class EventosPublicados implements AutoCloseable {

    private static final Duration ESPERA_PADRAO = Duration.ofSeconds(30);

    private final AssinanteDeTeste assinante;

    private EventosPublicados(AssinanteDeTeste assinante) {
        this.assinante = assinante;
    }

    public static EventosPublicados observar(InfraVolta infra) {
        return new EventosPublicados(infra.assinante());
    }

    /** Every event of that type already published, in arrival order. */
    public <T extends Evento> List<Envelope<T>> todos(Class<T> tipo) {
        List<Envelope<T>> encontrados = new ArrayList<>();
        for (String recebido : assinante.recebidos()) {
            Envelope<Evento> envelope = legivel(recebido);
            if (envelope != null && tipo.isInstance(envelope.dados())) {
                @SuppressWarnings("unchecked")
                Envelope<T> doTipo = (Envelope<T>) (Envelope<?>) envelope;
                encontrados.add(doTipo);
            }
        }
        return encontrados;
    }

    public <T extends Evento> List<Envelope<T>> todos(Class<T> tipo, Predicate<T> filtro) {
        return todos(tipo).stream().filter(envelope -> filtro.test(envelope.dados())).toList();
    }

    /** Waits for the first event of the type that matches, and returns it. */
    public <T extends Evento> Envelope<T> aguardar(Class<T> tipo, Predicate<T> filtro) {
        return Awaitility.await().atMost(ESPERA_PADRAO).pollInterval(Duration.ofMillis(50))
                .until(() -> todos(tipo, filtro), lista -> !lista.isEmpty())
                .getFirst();
    }

    private static Envelope<Evento> legivel(String valor) {
        try {
            return JsonEventos.ler(valor);
        } catch (EventoIlegivelException e) {
            return null;
        }
    }

    @Override
    public void close() {
        // The subscriber lives as long as the JVM, shared by every test class of the module.
    }
}

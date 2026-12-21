package br.pucminas.largada.plataforma.eventos;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;

import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Carries the trace through NATS and CloudEvents (section 13.1). Without tracing it does nothing, so the services
 * do not need to know whether it is on.
 */
public class Rastro {

    private final Tracer tracer;
    private final Propagator propagador;

    public Rastro(Tracer tracer, Propagator propagador) {
        this.tracer = tracer;
        this.propagador = propagador;
    }

    public void injetar(BiConsumer<String, String> cabecalho) {
        if (tracer == null || propagador == null || tracer.currentSpan() == null) {
            return;
        }
        propagador.inject(tracer.currentSpan().context(), cabecalho, BiConsumer::accept);
    }

    /** Runs the work as a continuation of the trace that came with the message. */
    public void continuar(String nome, Function<String, String> cabecalho, Runnable trabalho) {
        if (tracer == null || propagador == null) {
            trabalho.run();
            return;
        }
        Span span = propagador.extract(cabecalho, Function::apply).name(nome).kind(Span.Kind.CONSUMER).start();
        try (Tracer.SpanInScope ignorado = tracer.withSpan(span)) {
            trabalho.run();
        } catch (RuntimeException erro) {
            span.error(erro);
            throw erro;
        } finally {
            span.end();
        }
    }
}

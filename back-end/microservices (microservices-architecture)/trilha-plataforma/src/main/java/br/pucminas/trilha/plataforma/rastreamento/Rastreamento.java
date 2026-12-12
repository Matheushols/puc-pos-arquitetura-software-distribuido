package br.pucminas.trilha.plataforma.rastreamento;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanContext;
import io.opentelemetry.api.trace.propagation.W3CTraceContextPropagator;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.propagation.TextMapGetter;

import java.util.List;
import java.util.Map;

/**
 * Section 12.1: the outbox breaks the thread between the request and the publication, so the {@code traceparent}
 * travels inside the envelope. Without the OpenTelemetry agent (tests, local runs) these calls do nothing.
 */
public final class Rastreamento {

    public static final String CABECALHO = "traceparent";

    private static final TextMapGetter<Map<String, String>> LEITOR = new TextMapGetter<>() {
        @Override
        public Iterable<String> keys(Map<String, String> portador) {
            return portador.keySet();
        }

        @Override
        public String get(Map<String, String> portador, String chave) {
            return portador == null ? null : portador.get(chave);
        }
    };

    private Rastreamento() {
    }

    /** The W3C traceparent of the current span, or null when nothing is being traced. */
    public static String traceparentAtual() {
        SpanContext contexto = Span.current().getSpanContext();
        if (!contexto.isValid()) {
            return null;
        }
        return String.join("-", List.of("00", contexto.getTraceId(), contexto.getSpanId(),
                contexto.getTraceFlags().asHex()));
    }

    /** The context a traceparent describes: spans opened inside it continue that trace. */
    public static Context contextoDe(String traceparent) {
        if (traceparent == null || traceparent.isBlank()) {
            return Context.current();
        }
        return W3CTraceContextPropagator.getInstance()
                .extract(Context.root(), Map.of(CABECALHO, traceparent), LEITOR);
    }
}

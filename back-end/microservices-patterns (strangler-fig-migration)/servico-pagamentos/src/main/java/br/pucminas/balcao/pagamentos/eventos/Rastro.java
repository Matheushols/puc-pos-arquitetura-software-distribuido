package br.pucminas.balcao.pagamentos.eventos;

import io.opentelemetry.api.trace.propagation.W3CTraceContextPropagator;
import io.opentelemetry.context.Context;

import java.util.HashMap;
import java.util.Map;

/**
 * Section 18.7: the {@code traceparent} of the current request or event, stored with the outbox row so the trace
 * survives the trip through the database. Without the OpenTelemetry agent it is null.
 */
public final class Rastro {

    private Rastro() {
    }

    public static String atual() {
        Map<String, String> cabecalhos = new HashMap<>();
        W3CTraceContextPropagator.getInstance().inject(Context.current(), cabecalhos, Map::put);
        return cabecalhos.get("traceparent");
    }
}

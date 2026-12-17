package br.pucminas.rotaviva.plataforma.rastreamento;

import io.grpc.Context;
import io.grpc.Contexts;
import io.grpc.Metadata;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;

/** Keeps the caller's trace (or starts one) in the call context, so outgoing calls continue it. */
public class InterceptorDeRastreamento implements ServerInterceptor {

    public static final Metadata.Key<String> TRACEPARENT =
            Metadata.Key.of("traceparent", Metadata.ASCII_STRING_MARSHALLER);
    public static final Context.Key<Traceparent> CHAVE = Context.key("rotaviva.traceparent");

    @Override
    public <Q, R> ServerCall.Listener<Q> interceptCall(ServerCall<Q, R> chamada, Metadata cabecalhos,
            ServerCallHandler<Q, R> proximo) {
        Traceparent rastro = Traceparent.ler(cabecalhos.get(TRACEPARENT)).orElseGet(Traceparent::novo);
        return Contexts.interceptCall(Context.current().withValue(CHAVE, rastro), chamada, cabecalhos, proximo);
    }

    public static String traceIdAtual() {
        Traceparent rastro = CHAVE.get();
        return rastro == null ? "-" : rastro.traceId();
    }
}

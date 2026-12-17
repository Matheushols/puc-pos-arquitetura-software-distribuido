package br.pucminas.rotaviva.plataforma.rastreamento;

import io.grpc.CallOptions;
import io.grpc.Channel;
import io.grpc.ClientCall;
import io.grpc.ClientInterceptor;
import io.grpc.ForwardingClientCall.SimpleForwardingClientCall;
import io.grpc.Metadata;
import io.grpc.MethodDescriptor;

/** Sends the current trace to the called service, with a new span id. */
public class PropagadorDeRastreamento implements ClientInterceptor {

    @Override
    public <Q, R> ClientCall<Q, R> interceptCall(MethodDescriptor<Q, R> metodo, CallOptions opcoes, Channel canal) {
        return new SimpleForwardingClientCall<>(canal.newCall(metodo, opcoes)) {
            @Override
            public void start(Listener<R> ouvinte, Metadata cabecalhos) {
                Traceparent atual = InterceptorDeRastreamento.CHAVE.get();
                Traceparent enviado = atual == null ? Traceparent.novo() : atual.filho();
                cabecalhos.put(InterceptorDeRastreamento.TRACEPARENT, enviado.toString());
                super.start(ouvinte, cabecalhos);
            }
        };
    }
}

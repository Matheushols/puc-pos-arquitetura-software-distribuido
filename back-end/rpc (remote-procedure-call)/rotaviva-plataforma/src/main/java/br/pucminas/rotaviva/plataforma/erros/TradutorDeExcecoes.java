package br.pucminas.rotaviva.plataforma.erros;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import io.grpc.ForwardingServerCallListener.SimpleForwardingServerCallListener;
import io.grpc.Metadata;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;

/** Closes the call with the right status when a service method throws (section 10.2). */
public class TradutorDeExcecoes implements ServerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(TradutorDeExcecoes.class);

    @Override
    public <Q, R> ServerCall.Listener<Q> interceptCall(ServerCall<Q, R> chamada, Metadata cabecalhos,
            ServerCallHandler<Q, R> proximo) {
        ServerCall.Listener<Q> ouvinte;
        try {
            ouvinte = proximo.startCall(chamada, cabecalhos);
        } catch (RuntimeException e) {
            fechar(chamada, e);
            return new ServerCall.Listener<>() {
            };
        }
        return new SimpleForwardingServerCallListener<>(ouvinte) {
            @Override
            public void onMessage(Q mensagem) {
                try {
                    super.onMessage(mensagem);
                } catch (RuntimeException e) {
                    fechar(chamada, e);
                }
            }

            @Override
            public void onHalfClose() {
                try {
                    super.onHalfClose();
                } catch (RuntimeException e) {
                    fechar(chamada, e);
                }
            }

            @Override
            public void onReady() {
                try {
                    super.onReady();
                } catch (RuntimeException e) {
                    fechar(chamada, e);
                }
            }
        };
    }

    private static void fechar(ServerCall<?, ?> chamada, RuntimeException erro) {
        StatusRuntimeException status = ErroRpc.traduzir(erro);
        if (status.getStatus().getCode() == Status.Code.INTERNAL) {
            log.error("erro inesperado em {}", chamada.getMethodDescriptor().getFullMethodName(), erro);
        }
        try {
            Metadata trailers = status.getTrailers() == null ? new Metadata() : status.getTrailers();
            chamada.close(status.getStatus(), trailers);
        } catch (IllegalStateException jaFechada) {
            log.debug("chamada ja fechada quando o erro chegou", erro);
        }
    }
}

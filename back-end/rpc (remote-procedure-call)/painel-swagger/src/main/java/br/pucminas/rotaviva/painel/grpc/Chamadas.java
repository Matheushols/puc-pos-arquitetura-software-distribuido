package br.pucminas.rotaviva.painel.grpc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;

import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.JsonNode;
import com.google.protobuf.MessageOrBuilder;

import br.pucminas.rotaviva.painel.PropriedadesPainel;
import io.grpc.Context;
import io.grpc.Metadata;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.AbstractStub;
import io.grpc.stub.MetadataUtils;
import io.grpc.stub.StreamObserver;

/** Puts the caller's token and the deadline on the stubs, and listens to server streams for a while. */
@Component
public class Chamadas {

    private static final Metadata.Key<String> AUTORIZACAO =
            Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER);

    private final PropriedadesPainel propriedades;

    public Chamadas(PropriedadesPainel propriedades) {
        this.propriedades = propriedades;
    }

    /** A unary call: the Authorization header goes as is in the metadata, with the panel deadline. */
    public <S extends AbstractStub<S>> S unaria(S stub, String autorizacao) {
        return comToken(stub, autorizacao).withDeadlineAfter(propriedades.prazo().toMillis(), TimeUnit.MILLISECONDS);
    }

    /**
     * Starts a server stream and collects what arrives for up to {@code segundos}, then cancels it.
     * An error from the server (other than the cancellation itself) is thrown as the call's status.
     */
    public <S extends AbstractStub<S>, T extends MessageOrBuilder> Escuta escutar(
            S stub, String autorizacao, int segundos, BiConsumer<S, StreamObserver<T>> chamada) {
        int duracao = Math.max(1, Math.min(segundos, (int) propriedades.escutaMaxima().toSeconds()));
        List<JsonNode> eventos = Collections.synchronizedList(new ArrayList<>());
        AtomicReference<Throwable> erro = new AtomicReference<>();
        CountDownLatch fim = new CountDownLatch(1);
        S comToken = comToken(stub, autorizacao);
        Context.CancellableContext contexto = Context.current().withCancellation();
        contexto.run(() -> chamada.accept(comToken, new StreamObserver<>() {
            @Override
            public void onNext(T mensagem) {
                if (eventos.size() < propriedades.eventosMaximos()) {
                    eventos.add(Json.de(mensagem));
                }
            }

            @Override
            public void onError(Throwable t) {
                erro.set(t);
                fim.countDown();
            }

            @Override
            public void onCompleted() {
                fim.countDown();
            }
        }));
        boolean encerradoPeloServidor = aguardar(fim, duracao);
        contexto.cancel(null);
        Throwable falha = erro.get();
        if (falha != null && Status.fromThrowable(falha).getCode() != Status.Code.CANCELLED) {
            throw falha instanceof StatusRuntimeException sre ? sre : Status.fromThrowable(falha).asRuntimeException();
        }
        String encerramento = encerradoPeloServidor ? "o servidor encerrou o fluxo" : "tempo de escuta esgotado";
        return new Escuta(duracao, encerramento, List.copyOf(eventos));
    }

    private static <S extends AbstractStub<S>> S comToken(S stub, String autorizacao) {
        Metadata cabecalhos = new Metadata();
        if (autorizacao != null && !autorizacao.isBlank()) {
            cabecalhos.put(AUTORIZACAO, autorizacao.trim());
        }
        return stub.withInterceptors(MetadataUtils.newAttachHeadersInterceptor(cabecalhos));
    }

    private static boolean aguardar(CountDownLatch fim, int segundos) {
        try {
            return fim.await(segundos, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}

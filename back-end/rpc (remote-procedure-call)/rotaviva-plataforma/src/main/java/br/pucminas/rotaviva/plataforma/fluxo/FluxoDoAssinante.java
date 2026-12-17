package br.pucminas.rotaviva.plataforma.fluxo;

import java.util.ArrayDeque;
import java.util.Queue;

import br.pucminas.rotaviva.plataforma.erros.ErroRpc;
import io.grpc.stub.ServerCallStreamObserver;
import io.grpc.stub.StreamObserver;

/**
 * One subscriber of a server stream (AcompanharVeiculo, AcompanharFrota, AcompanharAlertas...).
 *
 * <p>Producers call {@link #enviar} from any thread; messages go out only while the transport is ready
 * (HTTP/2 flow control), so a slow subscriber does not make the server buffer without limit. Past
 * {@code limite} waiting messages the stream ends with RESOURCE_EXHAUSTED, and the subscriber resumes
 * from its last message, as internal subscribers do with desde_ms.
 */
public final class FluxoDoAssinante<T> {

    private final ServerCallStreamObserver<T> saida;
    private final int limite;
    private final Queue<T> fila = new ArrayDeque<>();
    private Runnable aoEncerrar = () -> { };
    private boolean encerrado;

    public FluxoDoAssinante(StreamObserver<T> saida, int limite) {
        this.saida = (ServerCallStreamObserver<T>) saida;
        this.limite = limite;
        this.saida.setOnReadyHandler(this::drenar);
        this.saida.setOnCancelHandler(this::cancelado);
    }

    /** Runs once when the stream ends for any reason (cancelled, failed or completed). */
    public synchronized FluxoDoAssinante<T> aoEncerrar(Runnable acao) {
        this.aoEncerrar = acao;
        return this;
    }

    public synchronized void enviar(T mensagem) {
        if (encerrado) {
            return;
        }
        if (fila.size() >= limite) {
            falhar(ErroRpc.recursoEsgotado("assinante lento: retome a partir da ultima mensagem recebida"));
            return;
        }
        fila.add(mensagem);
        drenar();
    }

    public synchronized void concluir() {
        if (!encerrado) {
            encerrar();
            saida.onCompleted();
        }
    }

    public synchronized void falhar(Throwable erro) {
        if (!encerrado) {
            encerrar();
            saida.onError(ErroRpc.traduzir(erro));
        }
    }

    public synchronized boolean encerrado() {
        return encerrado;
    }

    private synchronized void drenar() {
        while (!encerrado && saida.isReady() && !fila.isEmpty()) {
            saida.onNext(fila.poll());
        }
    }

    private synchronized void cancelado() {
        if (!encerrado) {
            encerrar();
        }
    }

    private void encerrar() {
        encerrado = true;
        fila.clear();
        aoEncerrar.run();
    }
}

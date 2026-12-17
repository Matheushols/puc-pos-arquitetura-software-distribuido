package br.pucminas.rotaviva.simulador;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import br.pucminas.rotaviva.telemetria.v1.Posicao;
import br.pucminas.rotaviva.telemetria.v1.ResumoEnvio;
import br.pucminas.rotaviva.telemetria.v1.TelemetriaGrpc;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;

/**
 * One EnviarPosicoes call (client streaming). Positions sent in it stay unconfirmed until the
 * ResumoEnvio arrives; if the call falls, they are sent again in the next one (RN02 removes the copies).
 */
final class Envio implements StreamObserver<ResumoEnvio> {

    private final StreamObserver<Posicao> saida;
    private final CompletableFuture<ResumoEnvio> resumo = new CompletableFuture<>();
    private final List<Posicao> naoConfirmadas = new ArrayList<>();
    private final int limite;

    Envio(TelemetriaGrpc.TelemetriaStub telemetria, int limite) {
        this.saida = telemetria.enviarPosicoes(this);
        this.limite = limite;
    }

    void enviar(Posicao posicao) {
        saida.onNext(posicao);
        naoConfirmadas.add(posicao);
    }

    boolean cheio() {
        return naoConfirmadas.size() >= limite;
    }

    boolean caiu() {
        return resumo.isCompletedExceptionally();
    }

    List<Posicao> naoConfirmadas() {
        return List.copyOf(naoConfirmadas);
    }

    /** The truck lost signal: the call breaks without a summary. */
    void cair() {
        saida.onError(Status.UNAVAILABLE.withDescription("sem sinal").asRuntimeException());
    }

    /** Ends the call and waits for the summary of what the server kept. */
    ResumoEnvio fechar() throws ExecutionException, TimeoutException, InterruptedException {
        saida.onCompleted();
        return resumo.get(15, TimeUnit.SECONDS);
    }

    @Override
    public void onNext(ResumoEnvio valor) {
        resumo.complete(valor);
    }

    @Override
    public void onError(Throwable erro) {
        resumo.completeExceptionally(erro);
    }

    @Override
    public void onCompleted() {
        resumo.completeExceptionally(new IllegalStateException("chamada encerrada sem resumo"));
    }
}

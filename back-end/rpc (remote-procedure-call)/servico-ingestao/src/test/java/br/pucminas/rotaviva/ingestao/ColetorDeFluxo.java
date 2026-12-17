package br.pucminas.rotaviva.ingestao;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import org.awaitility.Awaitility;

import io.grpc.stub.StreamObserver;

/** Collects what a server stream delivers, to assert on it. */
class ColetorDeFluxo<T> implements StreamObserver<T> {

    final List<T> recebidas = new CopyOnWriteArrayList<>();
    final CompletableFuture<Void> fim = new CompletableFuture<>();

    @Override
    public void onNext(T valor) {
        recebidas.add(valor);
    }

    @Override
    public void onError(Throwable erro) {
        fim.completeExceptionally(erro);
    }

    @Override
    public void onCompleted() {
        fim.complete(null);
    }

    List<T> esperar(int quantidade) {
        Awaitility.await().atMost(5, TimeUnit.SECONDS).until(() -> recebidas.size() >= quantidade || fim.isDone());
        return List.copyOf(recebidas);
    }

    Throwable erro() {
        Awaitility.await().atMost(5, TimeUnit.SECONDS).until(fim::isDone);
        return fim.handle((ok, erro) -> erro).join();
    }
}

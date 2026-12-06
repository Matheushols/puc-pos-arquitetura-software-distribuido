package br.pucminas.lastro.pipeline.nucleo;

import java.util.Optional;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;

/**
 * One-way, point-to-point pipe between two stages. The queue is bounded, so a slow consumer makes
 * the producer wait (back-pressure) instead of piling items up in memory.
 */
public final class Cano<T> {

    private static final Object FIM = new Object();

    private final BlockingQueue<Object> fila;

    public Cano(int capacidade) {
        this.fila = new ArrayBlockingQueue<>(capacidade);
    }

    public void enviar(T item) {
        colocar(item);
    }

    /** Sends the end-of-stream marker. */
    public void fechar() {
        colocar(FIM);
    }

    /** Waits for the next item; empty means the end of the stream. */
    @SuppressWarnings("unchecked")
    public Optional<T> receber() {
        try {
            Object item = fila.take();
            return item == FIM ? Optional.empty() : Optional.of((T) item);
        } catch (InterruptedException e) {
            throw interrompido(e);
        }
    }

    private void colocar(Object item) {
        try {
            fila.put(item);
        } catch (InterruptedException e) {
            throw interrompido(e);
        }
    }

    private static PipelineInterrompido interrompido(InterruptedException causa) {
        Thread.currentThread().interrupt();
        return new PipelineInterrompido(causa);
    }
}

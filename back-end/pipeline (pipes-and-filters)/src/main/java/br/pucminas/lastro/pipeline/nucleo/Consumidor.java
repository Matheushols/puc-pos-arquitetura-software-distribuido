package br.pucminas.lastro.pipeline.nucleo;

/** The end point of a pipeline: it only receives. */
public interface Consumidor<E> {

    void consumir(E item);

    /** Called when the end of the stream arrives. */
    default void aoFinal() {
    }

    default String nome() {
        return getClass().getSimpleName();
    }
}

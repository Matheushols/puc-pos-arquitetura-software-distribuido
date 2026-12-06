package br.pucminas.lastro.pipeline.nucleo;

/**
 * A stage with a single task. A tester emits zero or one item per input, a transformer emits one.
 * Filters know each other only through the message types that flow in the pipes.
 */
public interface Filtro<E, S> {

    /** Processes one item; may emit zero, one or several items. */
    void processar(E entrada, Saida<S> saida);

    /** Called when the end of the stream arrives, before it is passed on. */
    default void aoFinal(Saida<S> saida) {
    }

    default String nome() {
        return getClass().getSimpleName();
    }
}

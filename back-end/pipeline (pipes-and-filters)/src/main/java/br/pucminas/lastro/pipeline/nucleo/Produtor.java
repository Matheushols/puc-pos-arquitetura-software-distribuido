package br.pucminas.lastro.pipeline.nucleo;

/** The starting point of a pipeline: it only emits. */
public interface Produtor<S> {

    void produzir(Saida<S> saida);

    default String nome() {
        return getClass().getSimpleName();
    }
}

package br.pucminas.lastro.pipeline.nucleo;

/** What a stage can do with an item: pass it on, drop it, or send it to the side channel. */
public interface Saida<S> {

    /** Sends the item through the pipe to the next filter. */
    void emitir(S item);

    /** Drops the current item; it is only counted as a discard. */
    void descartar();

    /** Diverts an item to the side channel (the quarantine), also counted as a discard. */
    void desviar(Desviado item);
}

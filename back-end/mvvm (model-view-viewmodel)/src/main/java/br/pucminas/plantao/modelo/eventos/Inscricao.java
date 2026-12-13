package br.pucminas.plantao.modelo.eventos;

/** A subscription to the model's events or to the clock ticks, cancelled when the screen closes (section 9.4). */
@FunctionalInterface
public interface Inscricao {

    void cancelar();
}

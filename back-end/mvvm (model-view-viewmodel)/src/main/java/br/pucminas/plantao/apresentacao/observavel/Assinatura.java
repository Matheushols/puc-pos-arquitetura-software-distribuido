package br.pucminas.plantao.apresentacao.observavel;

/** What {@code observar} returns: cancel it and the listener is no longer called. */
@FunctionalInterface
public interface Assinatura {

    void cancelar();
}

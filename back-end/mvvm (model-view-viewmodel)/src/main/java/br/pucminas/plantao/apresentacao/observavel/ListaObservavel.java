package br.pucminas.plantao.apresentacao.observavel;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** An observable list: replacing it with the same items in the same order tells nobody. */
public final class ListaObservavel<T> {

    private volatile List<T> itens = List.of();
    private final List<Consumer<List<T>>> ouvintes = new CopyOnWriteArrayList<>();

    public List<T> itens() {
        return itens;
    }

    public void substituir(List<T> novos) {
        List<T> copia = List.copyOf(novos);
        synchronized (this) {
            if (itens.equals(copia)) {
                return;
            }
            itens = copia;
        }
        for (Consumer<List<T>> ouvinte : ouvintes) {
            ouvinte.accept(copia);
        }
    }

    public Assinatura observar(Consumer<List<T>> ouvinte) {
        ouvintes.add(ouvinte);
        return () -> ouvintes.remove(ouvinte);
    }

    public int quantidadeDeOuvintes() {
        return ouvintes.size();
    }
}

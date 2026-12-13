package br.pucminas.plantao.apresentacao.observavel;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Section 8.2: an observable value, the heart of the binding. Plain Java, no Vaadin. Listeners are told only when
 * the value really changes, so a clock tick that changes nothing sends nothing to the browser (section 9.1).
 */
public final class Propriedade<T> {

    private volatile T valor;
    private final List<Consumer<T>> ouvintes = new CopyOnWriteArrayList<>();

    public Propriedade(T inicial) {
        this.valor = inicial;
    }

    /**
     * A property computed from others: recalculated whenever one of the sources changes. Used for "is this
     * command enabled?", which depends on several fields.
     */
    public static <R> Propriedade<R> calculada(Supplier<R> calculo, Propriedade<?>... fontes) {
        Propriedade<R> calculada = new Propriedade<>(calculo.get());
        for (Propriedade<?> fonte : fontes) {
            fonte.observar(qualquer -> calculada.definir(calculo.get()));
        }
        return calculada;
    }

    public T get() {
        return valor;
    }

    public void definir(T novo) {
        synchronized (this) {
            if (Objects.equals(valor, novo)) {
                return;
            }
            valor = novo;
        }
        for (Consumer<T> ouvinte : ouvintes) {
            ouvinte.accept(novo);
        }
    }

    public Assinatura observar(Consumer<T> ouvinte) {
        ouvintes.add(ouvinte);
        return () -> ouvintes.remove(ouvinte);
    }

    public int quantidadeDeOuvintes() {
        return ouvintes.size();
    }

    @Override
    public String toString() {
        return String.valueOf(valor);
    }
}

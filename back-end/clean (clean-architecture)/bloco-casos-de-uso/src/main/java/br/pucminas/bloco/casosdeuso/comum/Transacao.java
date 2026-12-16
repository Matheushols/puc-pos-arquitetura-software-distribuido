package br.pucminas.bloco.casosdeuso.comum;

import br.pucminas.bloco.casosdeuso.portas.UnidadeDeTrabalho;

import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/**
 * Runs the work of a use case in one unit of work. The work returns what to tell the presenter, and the presenter
 * is called only after the commit: it never shows a result that was rolled back.
 */
public final class Transacao {

    private Transacao() {
    }

    public static void executarEApresentar(UnidadeDeTrabalho unidadeDeTrabalho, Supplier<Runnable> trabalho) {
        AtomicReference<Runnable> apresentacao = new AtomicReference<>();
        unidadeDeTrabalho.executar(() -> apresentacao.set(trabalho.get()));
        apresentacao.get().run();
    }
}

package br.pucminas.plateia.unidade.reserva;

import java.util.ArrayDeque;
import java.util.Deque;

/** What was already held, to give back in reverse order if a later step fails (9.2). */
final class Compensacoes {

    private final Deque<Runnable> desfazer = new ArrayDeque<>();

    void registrar(Runnable passo) {
        desfazer.push(passo);
    }

    void desfazerTudo() {
        while (!desfazer.isEmpty()) {
            desfazer.pop().run();
        }
    }
}

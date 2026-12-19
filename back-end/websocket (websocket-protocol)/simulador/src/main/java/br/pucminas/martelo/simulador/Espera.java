package br.pucminas.martelo.simulador;

import java.time.Duration;
import java.util.random.RandomGenerator;

/** Section 10.2: exponential backoff with jitter, from 0.5 s to 10 s, each one between 50% and 100% of the value. */
final class Espera {

    private static final long INICIAL_MS = 500;
    private static final long MAXIMA_MS = 10_000;
    private static final int DOBRAS = 5;

    private final RandomGenerator sorteio;
    private int tentativas;

    Espera(RandomGenerator sorteio) {
        this.sorteio = sorteio;
    }

    Duration proxima() {
        long cheia = Math.min(MAXIMA_MS, INICIAL_MS << Math.min(tentativas++, DOBRAS));
        return Duration.ofMillis(cheia / 2 + sorteio.nextLong(cheia / 2 + 1));
    }

    void conectou() {
        tentativas = 0;
    }
}

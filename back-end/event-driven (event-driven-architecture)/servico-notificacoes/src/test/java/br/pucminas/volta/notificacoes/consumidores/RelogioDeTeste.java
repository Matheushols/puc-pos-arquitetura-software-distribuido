package br.pucminas.volta.notificacoes.consumidores;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Runs from 14h of a fixed day in Sao Paulo until a test fixes it at a given instant. Following the wall clock made
 * the tests depend on the hour they ran: between 22h and 8h every notification waited for the morning (RN17).
 */
class RelogioDeTeste extends Clock {

    /** Monday 07/12/2026, 14h in Sao Paulo: far from the quiet hours on both sides. */
    private static final Instant TARDE = Instant.parse("2026-12-07T17:00:00Z");

    private final long inicio = System.nanoTime();
    private final AtomicReference<Instant> fixo = new AtomicReference<>();

    void fixar(Instant instante) {
        fixo.set(instante);
    }

    void soltar() {
        fixo.set(null);
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zona) {
        return this;
    }

    @Override
    public Instant instant() {
        Instant instante = fixo.get();
        return instante == null ? TARDE.plus(Duration.ofNanos(System.nanoTime() - inicio)) : instante;
    }
}

package br.pucminas.volta.notificacoes.consumidores;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

/** Follows the wall clock until a test fixes it at a given instant. */
class RelogioDeTeste extends Clock {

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
        return instante == null ? Instant.now() : instante;
    }
}

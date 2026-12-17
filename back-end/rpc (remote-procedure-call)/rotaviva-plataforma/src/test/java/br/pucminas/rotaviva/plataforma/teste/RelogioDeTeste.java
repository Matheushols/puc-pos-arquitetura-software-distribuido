package br.pucminas.rotaviva.plataforma.teste;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

/** A clock the tests move by hand: the example of section 16 happens on 15/03/2027. */
public final class RelogioDeTeste extends Clock {

    private final AtomicReference<Instant> agora;

    public RelogioDeTeste(Instant inicio) {
        this.agora = new AtomicReference<>(inicio);
    }

    public void definir(Instant instante) {
        agora.set(instante);
    }

    public void avancar(Duration tempo) {
        agora.updateAndGet(instante -> instante.plus(tempo));
    }

    @Override
    public Instant instant() {
        return agora.get();
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zona) {
        return this;
    }
}

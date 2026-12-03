package br.pucminas.rango;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** A clock the end-to-end tests can move, since opening hours depend on the time of day. */
public class RelogioAjustavel extends Clock {

    private volatile Instant agora;

    public RelogioAjustavel(Instant agora) {
        this.agora = agora;
    }

    public void ajustarPara(Instant instante) {
        this.agora = instante;
    }

    @Override
    public Instant instant() {
        return agora;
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

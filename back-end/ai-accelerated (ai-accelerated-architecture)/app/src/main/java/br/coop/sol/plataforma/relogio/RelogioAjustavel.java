package br.coop.sol.plataforma.relogio;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

/** The application clock. It keeps running from any instant, so the example of section 19 can happen in 2027. */
public class RelogioAjustavel extends Clock {

    private final ZoneId fuso;
    private volatile Duration deslocamento = Duration.ZERO;

    public RelogioAjustavel(ZoneId fuso) {
        this.fuso = fuso;
    }

    public void ajustarPara(Instant instante) {
        deslocamento = Duration.between(Instant.now(), instante);
    }

    @Override
    public Instant instant() {
        return Instant.now().plus(deslocamento);
    }

    @Override
    public ZoneId getZone() {
        return fuso;
    }

    @Override
    public Clock withZone(ZoneId zona) {
        return Clock.fixed(instant(), zona);
    }
}

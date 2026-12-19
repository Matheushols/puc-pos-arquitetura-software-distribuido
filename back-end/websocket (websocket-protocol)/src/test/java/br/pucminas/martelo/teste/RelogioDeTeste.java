package br.pucminas.martelo.teste;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

/** The auction clock shared by every instance of the tests. Runs normally until someone stops it. */
public final class RelogioDeTeste extends Clock {

    public static final RelogioDeTeste UNICO = new RelogioDeTeste();

    private volatile Instant parado;

    private RelogioDeTeste() {
    }

    public void parar(Instant instante) {
        parado = instante;
    }

    public void soltar() {
        parado = null;
    }

    @Override
    public Instant instant() {
        Instant fixo = parado;
        return fixo != null ? fixo : Instant.now().truncatedTo(ChronoUnit.MILLIS);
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

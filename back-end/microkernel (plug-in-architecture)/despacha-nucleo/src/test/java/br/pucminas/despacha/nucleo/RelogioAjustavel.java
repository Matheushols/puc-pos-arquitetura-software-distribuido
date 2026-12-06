package br.pucminas.despacha.nucleo;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

/** A clock the test moves forward by hand. */
public class RelogioAjustavel extends Clock {

    private Instant agora;
    private final ZoneId zona;

    public RelogioAjustavel(Instant inicio) {
        this(inicio, ZoneId.of("America/Sao_Paulo"));
    }

    private RelogioAjustavel(Instant inicio, ZoneId zona) {
        this.agora = inicio;
        this.zona = zona;
    }

    public void avancar(Duration quanto) {
        agora = agora.plus(quanto);
    }

    @Override
    public ZoneId getZone() {
        return zona;
    }

    @Override
    public Clock withZone(ZoneId novaZona) {
        return new RelogioAjustavel(agora, novaZona);
    }

    @Override
    public Instant instant() {
        return agora;
    }
}

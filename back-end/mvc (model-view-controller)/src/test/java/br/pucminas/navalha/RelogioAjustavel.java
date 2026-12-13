package br.pucminas.navalha;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** A clock the tests move by hand: "it is Saturday 08:00", "15 minutes later". */
public class RelogioAjustavel extends Clock {

    private volatile Instant agora = Instant.parse("2026-12-19T11:00:00Z");

    public void ajustar(String instanteComFuso) {
        this.agora = OffsetDateTime.parse(instanteComFuso).toInstant();
    }

    public void avancar(Duration duracao) {
        this.agora = agora.plus(duracao);
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zona) {
        return Clock.fixed(agora, zona);
    }

    @Override
    public Instant instant() {
        return agora;
    }
}

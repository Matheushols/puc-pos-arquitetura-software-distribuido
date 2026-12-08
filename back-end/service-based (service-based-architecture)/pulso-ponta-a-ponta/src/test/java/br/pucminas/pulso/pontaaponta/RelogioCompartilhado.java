package br.pucminas.pulso.pontaaponta;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** One clock for the four services, moved by hand through the month of section 15. */
public class RelogioCompartilhado extends Clock {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    private volatile Instant agora = Instant.now();

    public void ajustar(LocalDateTime dataHora) {
        agora = dataHora.atZone(FUSO).toInstant();
    }

    @Override
    public ZoneId getZone() {
        return FUSO;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return this;
    }

    @Override
    public Instant instant() {
        return agora;
    }
}

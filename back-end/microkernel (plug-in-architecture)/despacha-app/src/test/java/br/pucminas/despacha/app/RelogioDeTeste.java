package br.pucminas.despacha.app;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

/** Replaces the system clock so tests can stand at 2026-12-06 14:30 UTC and walk forward (T25). */
public class RelogioDeTeste extends Clock {

    public static final Instant INICIO = Instant.parse("2026-12-06T14:30:00Z");

    private Instant agora = INICIO;

    public void voltarAoInicio() {
        agora = INICIO;
    }

    public void avancar(Duration quanto) {
        agora = agora.plus(quanto);
    }

    @Override
    public ZoneId getZone() {
        return ZoneId.of("America/Sao_Paulo");
    }

    @Override
    public Clock withZone(ZoneId zona) {
        return this;
    }

    @Override
    public Instant instant() {
        return agora;
    }

    @TestConfiguration
    public static class Configuracao {

        @Bean
        @Primary
        RelogioDeTeste relogioDeTeste() {
            return new RelogioDeTeste();
        }
    }
}

package br.pucminas.balcao.lojas.prazos;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * RN08: one hour for what is paid until 21:00. After that the hour starts when the store opens the next day, and
 * before opening it starts when the store opens.
 */
public record PrazoDeSeparacao(ZoneId fuso, LocalTime abertura) {

    private static final Duration UMA_HORA = Duration.ofMinutes(60);
    private static final LocalTime ULTIMO_HORARIO = LocalTime.of(21, 0);

    public Instant para(Instant pagoEm) {
        ZonedDateTime local = pagoEm.atZone(fuso);
        if (local.toLocalTime().isAfter(ULTIMO_HORARIO)) {
            return naAbertura(local.toLocalDate().plusDays(1)).plus(UMA_HORA);
        }
        if (local.toLocalTime().isBefore(abertura)) {
            return naAbertura(local.toLocalDate()).plus(UMA_HORA);
        }
        return pagoEm.plus(UMA_HORA);
    }

    private Instant naAbertura(LocalDate dia) {
        return dia.atTime(abertura).atZone(fuso).toInstant();
    }
}

package br.pucminas.volta.notificacoes.dominio;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/** RN17: what is not urgent and is created between 22h and 8h (local time) waits until 8h. */
public final class HorarioDeSilencio {

    private final ZoneId fuso;
    private final LocalTime inicio;
    private final LocalTime fim;

    public HorarioDeSilencio(ZoneId fuso, LocalTime inicio, LocalTime fim) {
        this.fuso = fuso;
        this.inicio = inicio;
        this.fim = fim;
    }

    public Instant agendarPara(Instant criadaEm, boolean urgente) {
        if (urgente) {
            return criadaEm;
        }
        ZonedDateTime local = criadaEm.atZone(fuso);
        LocalTime hora = local.toLocalTime();
        if (!hora.isBefore(inicio)) {
            return local.toLocalDate().plusDays(1).atTime(fim).atZone(fuso).toInstant();
        }
        if (hora.isBefore(fim)) {
            return local.toLocalDate().atTime(fim).atZone(fuso).toInstant();
        }
        return criadaEm;
    }
}

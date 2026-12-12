package br.pucminas.navalha.modelo.servicos;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

/**
 * Everything the slot calculation needs about one professional on one day: the journey (empty on a day off) and
 * the busy intervals, which are the blocks and the active bookings.
 */
public record DiaDeTrabalho(LocalDate data, ZoneId fuso, Optional<JornadaDoDia> jornada, List<Intervalo> ocupados) {

    public Instant instante(LocalTime hora) {
        return data.atTime(hora).atZone(fuso).toInstant();
    }
}

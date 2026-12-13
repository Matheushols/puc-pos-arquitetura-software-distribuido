package br.pucminas.navalha.modelo.dados;

import java.time.DayOfWeek;
import java.time.LocalTime;

/** RF04: one day of the weekly journey; {@code inicio == null} is a day off. */
public record JornadaDia(DayOfWeek dia, LocalTime inicio, LocalTime fim, LocalTime pausaInicio, LocalTime pausaFim) {

    public boolean trabalha() {
        return inicio != null;
    }
}

package br.pucminas.navalha.modelo.servicos;

import java.time.LocalTime;

/** The working hours of one day, in the salon's local time; the pause is optional. */
public record JornadaDoDia(LocalTime inicio, LocalTime fim, LocalTime pausaInicio, LocalTime pausaFim) {

    public static JornadaDoDia semPausa(LocalTime inicio, LocalTime fim) {
        return new JornadaDoDia(inicio, fim, null, null);
    }

    public boolean temPausa() {
        return pausaInicio != null;
    }
}

package br.pucminas.navalha.modelo.dados;

import java.time.LocalDate;
import java.util.List;

/** The free starts of a day; {@code aviso} explains an empty list when the day itself cannot be booked. */
public record HorariosDoDia(LocalDate dia, List<HorarioLivre> horarios, String aviso) {

    public static HorariosDoDia recusado(LocalDate dia, String aviso) {
        return new HorariosDoDia(dia, List.of(), aviso);
    }
}

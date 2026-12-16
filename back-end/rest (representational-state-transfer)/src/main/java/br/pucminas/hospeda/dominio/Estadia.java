package br.pucminas.hospeda.dominio;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;

/** The nights between check-in and check-out: arriving on the 27th and leaving on the 30th is three nights. */
public record Estadia(LocalDate chegada, LocalDate saida) {

    public Estadia {
        Objects.requireNonNull(chegada, "chegada");
        Objects.requireNonNull(saida, "saida");
        if (!saida.isAfter(chegada)) {
            throw new EstadiaInvalida("A data de saída precisa ser posterior à de chegada.");
        }
    }

    public int noites() {
        return (int) ChronoUnit.DAYS.between(chegada, saida);
    }

    /** Each night of the stay, named by the date it starts. */
    public List<LocalDate> listaDeNoites() {
        return chegada.datesUntil(saida).toList();
    }

    public boolean incluiAlgumaNoiteEntre(LocalDate inicio, LocalDate fim) {
        return !chegada.isAfter(fim) && saida.isAfter(inicio);
    }
}

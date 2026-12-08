package br.pucminas.pulso.matriculas.dominio;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** A closed range of days, both ends included. */
public record Periodo(LocalDate inicio, LocalDate fim) {

    public Periodo {
        if (fim.isBefore(inicio)) {
            throw new IllegalArgumentException("O fim do período não pode ser anterior ao início.");
        }
    }

    public int dias() {
        return (int) ChronoUnit.DAYS.between(inicio, fim) + 1;
    }

    public boolean contem(LocalDate dia) {
        return !dia.isBefore(inicio) && !dia.isAfter(fim);
    }

    public boolean sobrepoe(Periodo outro) {
        return !outro.fim.isBefore(inicio) && !outro.inicio.isAfter(fim);
    }
}

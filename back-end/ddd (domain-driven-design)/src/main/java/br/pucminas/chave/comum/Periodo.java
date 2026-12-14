package br.pucminas.chave.comum;

import org.jmolecules.ddd.annotation.ValueObject;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/** A span of days, both ends included: a lease from 2027-01-15 to 2029-07-14 lasts 30 months. */
@ValueObject
public record Periodo(LocalDate inicio, LocalDate fim) {

    public Periodo {
        Objects.requireNonNull(inicio, "inicio");
        Objects.requireNonNull(fim, "fim");
        if (fim.isBefore(inicio)) throw new IllegalArgumentException("O fim vem antes do início");
    }

    public static Periodo deMeses(LocalDate inicio, int meses) {
        if (meses <= 0) throw new IllegalArgumentException("O prazo precisa ter pelo menos um mês");
        return new Periodo(inicio, inicio.plusMonths(meses).minusDays(1));
    }

    /** The first day after the period: the natural move-out date. */
    public LocalDate fimExclusivo() {
        return fim.plusDays(1);
    }

    public long meses() {
        return ChronoUnit.MONTHS.between(inicio, fimExclusivo());
    }

    /** Whole months between a move-out date and the end of the period (a partial month is not counted). */
    public long mesesRestantesApos(LocalDate devolucao) {
        if (!devolucao.isAfter(inicio)) return meses();
        return Math.max(0, ChronoUnit.MONTHS.between(devolucao, fimExclusivo()));
    }

    public boolean contem(LocalDate data) {
        return !data.isBefore(inicio) && !data.isAfter(fim);
    }
}

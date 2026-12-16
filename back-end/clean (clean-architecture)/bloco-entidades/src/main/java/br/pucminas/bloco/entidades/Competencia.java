package br.pucminas.bloco.entidades;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/** The month the expenses, the apportionment and the quotas refer to. */
public record Competencia(YearMonth mes) implements Comparable<Competencia> {

    private static final DateTimeFormatter ROTULO = DateTimeFormatter.ofPattern("MM/yyyy");

    public Competencia {
        Objects.requireNonNull(mes, "mes");
    }

    /** "2026-12". */
    public static Competencia de(String aaaaMm) {
        return new Competencia(YearMonth.parse(aaaaMm));
    }

    public static Competencia de(LocalDate dia) {
        return new Competencia(YearMonth.from(dia));
    }

    public Competencia anterior() {
        return new Competencia(mes.minusMonths(1));
    }

    /** RN06: on {@code dia} of the following month, or the next business day. */
    public LocalDate vencimento(int dia, CalendarioBancario calendario) {
        YearMonth seguinte = mes.plusMonths(1);
        return calendario.esteOuProximoDiaUtil(seguinte.atDay(Math.min(dia, seguinte.lengthOfMonth())));
    }

    /** "12/2026". */
    public String rotulo() {
        return mes.format(ROTULO);
    }

    @Override
    public int compareTo(Competencia outra) {
        return mes.compareTo(outra.mes);
    }

    @Override
    public String toString() {
        return mes.toString();
    }
}

package br.pucminas.chave.comum;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import org.jmolecules.ddd.annotation.ValueObject;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Objects;

/** The month a charge refers to: the competência of January 2027 is "2027-01". */
@ValueObject
public record Competencia(YearMonth mes) implements Comparable<Competencia> {

    public Competencia {
        Objects.requireNonNull(mes, "mes");
    }

    public static Competencia de(LocalDate data) {
        return new Competencia(YearMonth.from(data));
    }

    @JsonCreator
    public static Competencia de(String texto) {
        return new Competencia(YearMonth.parse(texto));
    }

    public LocalDate primeiroDia() {
        return mes.atDay(1);
    }

    public LocalDate ultimoDia() {
        return mes.atEndOfMonth();
    }

    public int dias() {
        return mes.lengthOfMonth();
    }

    public Competencia seguinte() {
        return new Competencia(mes.plusMonths(1));
    }

    @JsonValue
    @Override
    public String toString() {
        return mes.toString();
    }

    @Override
    public int compareTo(Competencia outra) {
        return mes.compareTo(outra.mes);
    }
}

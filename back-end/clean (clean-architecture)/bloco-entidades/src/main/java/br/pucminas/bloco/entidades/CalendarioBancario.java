package br.pucminas.bloco.entidades;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.MonthDay;
import java.util.Set;

/**
 * RN06: days without banking hours are weekends and national holidays, including the movable ones banks close on
 * (Carnival Monday and Tuesday, Good Friday and Corpus Christi).
 */
public final class CalendarioBancario {

    private static final Set<MonthDay> FERIADOS_FIXOS = Set.of(
            MonthDay.of(1, 1), MonthDay.of(4, 21), MonthDay.of(5, 1), MonthDay.of(9, 7), MonthDay.of(10, 12),
            MonthDay.of(11, 2), MonthDay.of(11, 15), MonthDay.of(11, 20), MonthDay.of(12, 25));

    private static final CalendarioBancario NACIONAL = new CalendarioBancario();

    private CalendarioBancario() {
    }

    public static CalendarioBancario nacional() {
        return NACIONAL;
    }

    public boolean ehDiaUtil(LocalDate dia) {
        return dia.getDayOfWeek() != DayOfWeek.SATURDAY
                && dia.getDayOfWeek() != DayOfWeek.SUNDAY
                && !FERIADOS_FIXOS.contains(MonthDay.from(dia))
                && !ehFeriadoMovel(dia);
    }

    /** The day itself when it is a business day, otherwise the next one. */
    public LocalDate esteOuProximoDiaUtil(LocalDate dia) {
        LocalDate resultado = dia;
        while (!ehDiaUtil(resultado)) {
            resultado = resultado.plusDays(1);
        }
        return resultado;
    }

    private static boolean ehFeriadoMovel(LocalDate dia) {
        LocalDate pascoa = pascoa(dia.getYear());
        return dia.equals(pascoa.minusDays(48)) || dia.equals(pascoa.minusDays(47))
                || dia.equals(pascoa.minusDays(2)) || dia.equals(pascoa.plusDays(60));
    }

    /** Easter Sunday in the Gregorian calendar (anonymous algorithm, Meeus/Jones/Butcher). */
    static LocalDate pascoa(int ano) {
        int a = ano % 19;
        int b = ano / 100;
        int c = ano % 100;
        int d = b / 4;
        int e = b % 4;
        int f = (b + 8) / 25;
        int g = (b - f + 1) / 3;
        int h = (19 * a + b - d - g + 15) % 30;
        int i = c / 4;
        int k = c % 4;
        int l = (32 + 2 * e + 2 * i - h - k) % 7;
        int m = (a + 11 * h + 22 * l) / 451;
        int mes = (h + l - 7 * m + 114) / 31;
        int diaDoMes = ((h + l - 7 * m + 114) % 31) + 1;
        return LocalDate.of(ano, mes, diaDoMes);
    }
}

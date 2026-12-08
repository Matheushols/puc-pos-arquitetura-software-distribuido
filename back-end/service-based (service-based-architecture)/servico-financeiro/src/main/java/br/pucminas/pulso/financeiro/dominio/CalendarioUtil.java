package br.pucminas.pulso.financeiro.dominio;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.MonthDay;
import java.util.Set;

/** RN17: a due date on a weekend or national holiday only starts counting late on the next business day. */
public final class CalendarioUtil {

    private static final Set<MonthDay> FERIADOS_FIXOS = Set.of(
            MonthDay.of(1, 1),    // Confraternizacao Universal
            MonthDay.of(4, 21),   // Tiradentes
            MonthDay.of(5, 1),    // Dia do Trabalho
            MonthDay.of(9, 7),    // Independencia
            MonthDay.of(10, 12),  // Nossa Senhora Aparecida
            MonthDay.of(11, 2),   // Finados
            MonthDay.of(11, 15),  // Proclamacao da Republica
            MonthDay.of(11, 20),  // Zumbi e da Consciencia Negra (Lei 14.759/2023)
            MonthDay.of(12, 25)); // Natal

    private CalendarioUtil() {
    }

    /**
     * The day late payment starts to be counted from: the due date itself when it is a business day,
     * otherwise the next business day. Paying on that day is still on time.
     */
    public static LocalDate inicioAtraso(LocalDate vencimento) {
        LocalDate dia = vencimento;
        while (!diaUtil(dia)) {
            dia = dia.plusDays(1);
        }
        return dia;
    }

    public static boolean diaUtil(LocalDate dia) {
        return dia.getDayOfWeek() != DayOfWeek.SATURDAY
                && dia.getDayOfWeek() != DayOfWeek.SUNDAY
                && !feriadoNacional(dia);
    }

    static boolean feriadoNacional(LocalDate dia) {
        return FERIADOS_FIXOS.contains(MonthDay.from(dia)) || dia.equals(pascoa(dia.getYear()).minusDays(2));
    }

    /** Easter Sunday (anonymous Gregorian algorithm). Good Friday, two days before, is a national holiday. */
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
        int dia = ((h + l - 7 * m + 114) % 31) + 1;
        return LocalDate.of(ano, mes, dia);
    }
}

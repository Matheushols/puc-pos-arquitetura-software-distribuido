package br.pucminas.trilha.repasses.dominio;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;

/** The month of an amount, as "2026-12", in Brazilian time. */
public final class Competencia {

    public static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    /** RN17: the month is closed on the 5th day of the next month. */
    public static final int DIA_DO_FECHAMENTO = 5;

    private Competencia() {
    }

    public static String de(Instant instante) {
        return YearMonth.from(instante.atZone(FUSO)).toString();
    }

    public static String de(LocalDate dia) {
        return YearMonth.from(dia).toString();
    }

    public static String seguinte(String competencia) {
        return YearMonth.parse(competencia).plusMonths(1).toString();
    }

    public static String anterior(LocalDate hoje) {
        return YearMonth.from(hoje).minusMonths(1).toString();
    }

    public static String validar(String competencia) {
        return YearMonth.parse(competencia).toString();
    }
}

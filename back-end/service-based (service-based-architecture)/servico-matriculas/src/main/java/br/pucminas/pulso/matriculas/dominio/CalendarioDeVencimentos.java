package br.pucminas.pulso.matriculas.dominio;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;

/** RN03 and RN04: due dates of an enrollment, pushed by the frozen days of the freezes already started. */
public final class CalendarioDeVencimentos {

    static final int ULTIMO_DIA_DE_VENCIMENTO = 28;

    private CalendarioDeVencimentos() {
    }

    /** RN03: the day of the month of the enrollment, or 28 when it was created on the 29th, 30th or 31st. */
    public static int diaDeVencimento(LocalDate inicio) {
        return Math.min(inicio.getDayOfMonth(), ULTIMO_DIA_DE_VENCIMENTO);
    }

    /** Due date of monthly fee number n before any freeze. The first one is due on the enrollment day. */
    public static LocalDate vencimentoSemCongelamento(LocalDate inicio, int diaVencimento, int numero) {
        if (numero == 1) {
            return inicio;
        }
        return YearMonth.from(inicio).plusMonths(numero - 1L).atDay(diaVencimento);
    }

    /**
     * Due date of monthly fee n: each freeze that started on or before the (already pushed) date
     * pushes it by its days. Freezes that start later do not move it.
     */
    public static LocalDate vencimento(LocalDate inicio, int diaVencimento, int numero, List<Periodo> congelamentos) {
        LocalDate base = vencimentoSemCongelamento(inicio, diaVencimento, numero);
        if (numero == 1) {
            return base;
        }
        LocalDate data = base;
        long deslocamento = 0;
        for (Periodo congelamento : ordenados(congelamentos)) {
            if (!congelamento.inicio().isAfter(data)) {
                deslocamento += congelamento.dias();
                data = base.plusDays(deslocamento);
            }
        }
        return data;
    }

    private static List<Periodo> ordenados(List<Periodo> congelamentos) {
        return congelamentos.stream().sorted(Comparator.comparing(Periodo::inicio)).toList();
    }
}

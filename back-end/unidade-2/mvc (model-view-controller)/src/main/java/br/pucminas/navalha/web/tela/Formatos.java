package br.pucminas.navalha.web.tela;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** How values look on screen, in Brazilian Portuguese. Formatting only: no rule lives here. */
public final class Formatos {

    public static final Locale PT_BR = Locale.of("pt", "BR");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATA_LONGA = DateTimeFormatter.ofPattern("EEEE, dd/MM/yyyy", PT_BR);
    private static final DateTimeFormatter DATA_CURTA = DateTimeFormatter.ofPattern("dd/MM", PT_BR);
    private static final DateTimeFormatter MES = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", PT_BR);

    private Formatos() {
    }

    public static String moeda(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(PT_BR).format(valor).replace('\u00a0', ' ');
    }

    public static String numero(BigDecimal valor) {
        return NumberFormat.getNumberInstance(PT_BR).format(valor.stripTrailingZeros());
    }

    public static String hora(LocalTime hora) {
        return hora.format(HORA);
    }

    public static String hora(LocalDateTime instante) {
        return instante.format(HORA);
    }

    public static String dataLonga(LocalDate data) {
        return data.format(DATA_LONGA);
    }

    public static String dataCurta(LocalDate data) {
        return data.format(DATA_CURTA);
    }

    public static String mes(YearMonth mes) {
        return mes.format(MES);
    }

    public static String juntarComOu(java.util.List<String> nomes) {
        if (nomes.size() <= 1) {
            return String.join("", nomes);
        }
        return String.join(", ", nomes.subList(0, nomes.size() - 1)) + " ou " + nomes.getLast();
    }
}

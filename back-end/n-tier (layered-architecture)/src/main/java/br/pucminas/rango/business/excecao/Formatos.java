package br.pucminas.rango.business.excecao;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.Locale;

/** Brazilian formatting for the human-readable messages of business exceptions. */
public final class Formatos {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");

    private Formatos() {
    }

    public static String reais(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(PT_BR).format(valor).replace(' ', ' ');
    }

    public static String km(BigDecimal distancia) {
        return "%s km".formatted(umaCasa(distancia));
    }

    private static String umaCasa(BigDecimal valor) {
        NumberFormat formato = NumberFormat.getNumberInstance(PT_BR);
        formato.setMinimumFractionDigits(1);
        formato.setMaximumFractionDigits(1);
        return formato.format(valor.setScale(1, RoundingMode.HALF_UP));
    }
}

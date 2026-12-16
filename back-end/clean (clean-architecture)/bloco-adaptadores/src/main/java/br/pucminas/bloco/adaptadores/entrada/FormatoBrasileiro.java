package br.pucminas.bloco.adaptadores.entrada;

import br.pucminas.bloco.entidades.AreaComum;
import br.pucminas.bloco.entidades.Dinheiro;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** How amounts, dates and areas read in Portuguese, for the messages of every channel. */
public final class FormatoBrasileiro {

    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private FormatoBrasileiro() {
    }

    /** "18.600,00". */
    public static String numero(Dinheiro dinheiro) {
        return numero(dinheiro.valor());
    }

    public static String numero(BigDecimal valor) {
        DecimalFormat formato = new DecimalFormat("#,##0.00",
                DecimalFormatSymbols.getInstance(Locale.forLanguageTag("pt-BR")));
        return formato.format(valor.setScale(2, RoundingMode.HALF_UP));
    }

    /** "R$ 150,00". */
    public static String moeda(Dinheiro dinheiro) {
        return "R$ " + numero(dinheiro);
    }

    /** "16/01". */
    public static String diaMes(LocalDate dia) {
        return dia.format(DIA_MES);
    }

    /** "05/01/2027". */
    public static String data(LocalDate dia) {
        return dia.format(DATA);
    }

    /** "Salão reservado" or "Churrasqueira reservada". */
    public static String areaReservada(AreaComum area) {
        return switch (area) {
            case SALAO_FESTAS -> "Salão reservado";
            case CHURRASQUEIRA -> "Churrasqueira reservada";
        };
    }

    /** "O salão já está reservado" or "A churrasqueira já está reservada". */
    public static String areaJaReservada(AreaComum area) {
        return switch (area) {
            case SALAO_FESTAS -> "O salão já está reservado";
            case CHURRASQUEIRA -> "A churrasqueira já está reservada";
        };
    }
}

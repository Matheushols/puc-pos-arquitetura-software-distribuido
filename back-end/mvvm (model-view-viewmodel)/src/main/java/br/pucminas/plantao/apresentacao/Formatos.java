package br.pucminas.plantao.apresentacao;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Texts ready to show: the View receives strings, never decides how to format them. */
public final class Formatos {

    private static final Locale PT_BR = Locale.of("pt", "BR");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    private Formatos() {
    }

    public static String hora(Instant instante, ZoneId fuso) {
        return instante == null ? "" : HORA.format(instante.atZone(fuso));
    }

    public static String dataHora(Instant instante, ZoneId fuso) {
        return instante == null ? "" : DATA_HORA.format(instante.atZone(fuso));
    }

    public static String data(LocalDate data) {
        return data == null ? "" : DATA.format(data);
    }

    /** "72,7%" or "100%": one decimal only when the value is not whole. */
    public static String percentual(double valor) {
        return numero(valor) + "%";
    }

    /** "8 min", or "≈ 31 min" when the mean is not a whole number of minutes. */
    public static String minutosAproximados(double minutos) {
        long arredondado = Math.round(minutos);
        return (Math.abs(minutos - arredondado) < 1e-9 ? "" : "≈ ") + arredondado + " min";
    }

    public static String cpf(String digitos) {
        if (digitos == null || digitos.length() != 11) {
            return digitos == null ? "" : digitos;
        }
        return digitos.substring(0, 3) + "." + digitos.substring(3, 6) + "." + digitos.substring(6, 9) + "-"
                + digitos.substring(9);
    }

    private static String numero(double valor) {
        DecimalFormat formato = new DecimalFormat("0.#", DecimalFormatSymbols.getInstance(PT_BR));
        return formato.format(valor);
    }
}

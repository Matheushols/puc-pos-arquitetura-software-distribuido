package br.pucminas.lastro.pipeline.filtros;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * RN06: accepts a dot or a comma as the decimal separator, and either as the thousands separator.
 * The last separator is decimal only when one or two digits follow it: "1.250,00" and "1,250.00"
 * are 1250.00, while "1.250" is 1250.
 */
final class ConversorValor {

    private static final Pattern SOMENTE_DIGITOS = Pattern.compile("\\d+");

    private ConversorValor() {
    }

    static Optional<BigDecimal> converter(String texto) {
        if (texto == null) {
            return Optional.empty();
        }
        String limpo = texto.replace("R$", "").replaceAll("\\s", "");
        boolean negativo = limpo.startsWith("-");
        if (negativo || limpo.startsWith("+")) {
            limpo = limpo.substring(1);
        }
        int separador = Math.max(limpo.lastIndexOf(','), limpo.lastIndexOf('.'));
        int casas = limpo.length() - separador - 1;
        boolean temDecimais = separador >= 0 && casas >= 1 && casas <= 2;
        String inteiro = (temDecimais ? limpo.substring(0, separador) : limpo).replaceAll("[.,]", "");
        String fracao = temDecimais ? limpo.substring(separador + 1) : "0";
        if (!SOMENTE_DIGITOS.matcher(inteiro).matches() || !SOMENTE_DIGITOS.matcher(fracao).matches()) {
            return Optional.empty();
        }
        BigDecimal valor = new BigDecimal(inteiro + "." + fracao).setScale(2, RoundingMode.UNNECESSARY);
        return Optional.of(negativo ? valor.negate() : valor);
    }
}

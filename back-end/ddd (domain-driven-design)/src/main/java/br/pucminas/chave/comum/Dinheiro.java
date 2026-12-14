package br.pucminas.chave.comum;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import org.jmolecules.ddd.annotation.ValueObject;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.Objects;

/**
 * Section 9.3: an amount in reais, immutable, with at most two decimal places. All rounding of the domain
 * happens here, half up, so no other class does arithmetic with a loose {@link BigDecimal}. In JSON it is a
 * plain number.
 */
@ValueObject
public record Dinheiro(@JsonValue BigDecimal valor) implements Comparable<Dinheiro> {

    public static final Dinheiro ZERO = new Dinheiro(BigDecimal.ZERO);
    private static final BigDecimal CEM = BigDecimal.valueOf(100);

    public Dinheiro {
        Objects.requireNonNull(valor, "valor");
        if (valor.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Dinheiro tem no máximo 2 casas: " + valor.toPlainString());
        }
        valor = valor.setScale(2, RoundingMode.UNNECESSARY);
    }

    public static Dinheiro de(String valor) {
        return new Dinheiro(new BigDecimal(valor));
    }

    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public static Dinheiro de(BigDecimal valor) {
        return new Dinheiro(valor);
    }

    public Dinheiro mais(Dinheiro outro) {
        return new Dinheiro(valor.add(outro.valor));
    }

    public Dinheiro menos(Dinheiro outro) {
        return new Dinheiro(valor.subtract(outro.valor));
    }

    public Dinheiro vezes(BigDecimal fator) {
        return new Dinheiro(valor.multiply(fator).setScale(2, RoundingMode.HALF_UP));
    }

    public Dinheiro vezes(long fator) {
        return new Dinheiro(valor.multiply(BigDecimal.valueOf(fator)));
    }

    /** {@code percentual(8)} is 8% of this amount. */
    public Dinheiro percentual(BigDecimal percentual) {
        return new Dinheiro(valor.multiply(percentual).divide(CEM, 2, RoundingMode.HALF_UP));
    }

    /** This amount times {@code parte / total}, rounded once at the end. */
    public Dinheiro proporcional(long parte, long total) {
        if (total <= 0) throw new IllegalArgumentException("Total precisa ser positivo");
        return new Dinheiro(valor.multiply(BigDecimal.valueOf(parte))
                .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP));
    }

    /** This amount times {@code numerador / denominador}, rounded once at the end. */
    public Dinheiro fracao(BigDecimal numerador, BigDecimal denominador) {
        return new Dinheiro(valor.multiply(numerador).divide(denominador, 2, RoundingMode.HALF_UP));
    }

    public boolean maiorQue(Dinheiro outro) {
        return compareTo(outro) > 0;
    }

    public boolean menorQue(Dinheiro outro) {
        return compareTo(outro) < 0;
    }

    public boolean ehPositivo() {
        return valor.signum() > 0;
    }

    public boolean ehNegativo() {
        return valor.signum() < 0;
    }

    public Dinheiro absoluto() {
        return new Dinheiro(valor.abs());
    }

    public String formatado() {
        return NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR")).format(valor);
    }

    @Override
    public int compareTo(Dinheiro outro) {
        return valor.compareTo(outro.valor);
    }
}

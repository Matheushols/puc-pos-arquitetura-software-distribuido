package br.pucminas.bloco.entidades;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * An amount in reais. Never a {@code double}. Results of arithmetic keep their scale until they are rounded on
 * purpose: up for quotas (RN03) and half up for percentages (RN02, RN07).
 */
public record Dinheiro(BigDecimal valor) implements Comparable<Dinheiro> {

    public static final Dinheiro ZERO = new Dinheiro(BigDecimal.ZERO.setScale(2));

    /** Enough digits for an intermediate result that is only ever rounded up to cents afterwards. */
    private static final int ESCALA_INTERMEDIARIA = 10;
    private static final BigDecimal CEM = BigDecimal.valueOf(100);

    public Dinheiro {
        Objects.requireNonNull(valor, "valor");
    }

    /** "730.72": at most two decimal places. */
    public static Dinheiro de(String valor) {
        return de(new BigDecimal(valor));
    }

    public static Dinheiro de(BigDecimal valor) {
        return new Dinheiro(valor.setScale(2, RoundingMode.UNNECESSARY));
    }

    public static Dinheiro somar(Stream<Dinheiro> parcelas) {
        return parcelas.reduce(ZERO, Dinheiro::mais);
    }

    public Dinheiro mais(Dinheiro outro) {
        return new Dinheiro(valor.add(outro.valor));
    }

    public Dinheiro menos(Dinheiro outro) {
        return new Dinheiro(valor.subtract(outro.valor));
    }

    public Dinheiro negativo() {
        return new Dinheiro(valor.negate());
    }

    /**
     * The amount times an exact ratio. The division is rounded up at ten decimal places, so the result is never
     * below the exact value and rounding it up to cents afterwards gives the same cent as the exact value would.
     */
    public Dinheiro vezes(Razao razao) {
        return new Dinheiro(valor.multiply(BigDecimal.valueOf(razao.numerador()))
                .divide(BigDecimal.valueOf(razao.denominador()), ESCALA_INTERMEDIARIA, RoundingMode.CEILING));
    }

    /** {@code percentual}% of the amount, exact (dividing by 100 never repeats). */
    public Dinheiro percentual(BigDecimal percentual) {
        return new Dinheiro(valor.multiply(percentual).divide(CEM));
    }

    /** RN03: up to the next cent. */
    public Dinheiro arredondadoParaCima() {
        return new Dinheiro(valor.setScale(2, RoundingMode.CEILING));
    }

    /** RN07: to the nearest cent, half up. */
    public Dinheiro arredondado() {
        return new Dinheiro(valor.setScale(2, RoundingMode.HALF_UP));
    }

    public boolean ehPositivo() {
        return valor.signum() > 0;
    }

    public boolean ehZero() {
        return valor.signum() == 0;
    }

    @Override
    public int compareTo(Dinheiro outro) {
        return valor.compareTo(outro.valor);
    }

    /** 730.7 and 730.70 are the same amount. */
    @Override
    public boolean equals(Object objeto) {
        return objeto instanceof Dinheiro outro && valor.compareTo(outro.valor) == 0;
    }

    @Override
    public int hashCode() {
        return valor.stripTrailingZeros().hashCode();
    }

    @Override
    public String toString() {
        return valor.toPlainString();
    }
}

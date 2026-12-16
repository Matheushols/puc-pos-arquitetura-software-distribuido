package br.pucminas.bloco.entidades;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * RN07: a penalty of {@code multaPercentual}% and interest of {@code jurosMensalPercentual}% a month, pro rata by
 * day over 30-day months. The Civil Code (art. 1.336, § 1º) caps the penalty at 2%.
 */
public record PoliticaEncargos(BigDecimal multaPercentual, BigDecimal jurosMensalPercentual) {

    public static final BigDecimal MULTA_MAXIMA = new BigDecimal("2");
    private static final BigDecimal TRES_MIL = BigDecimal.valueOf(3000);

    public PoliticaEncargos {
        Objects.requireNonNull(multaPercentual, "multaPercentual");
        Objects.requireNonNull(jurosMensalPercentual, "jurosMensalPercentual");
        if (multaPercentual.signum() < 0 || multaPercentual.compareTo(MULTA_MAXIMA) > 0) {
            throw new IllegalArgumentException("a multa deve ficar entre 0% e 2% (Código Civil, art. 1.336, § 1º)");
        }
        if (jurosMensalPercentual.signum() < 0) throw new IllegalArgumentException("juros negativos");
    }

    public static PoliticaEncargos codigoCivil() {
        return new PoliticaEncargos(new BigDecimal("2"), new BigDecimal("1"));
    }

    public Encargos calcular(Dinheiro valor, long diasDeAtraso) {
        if (diasDeAtraso <= 0) return Encargos.NENHUM;
        Dinheiro multa = valor.percentual(multaPercentual).arredondado();
        // valor x juros% x dias / 30, divided once so nothing is rounded before the end.
        Dinheiro juros = new Dinheiro(valor.valor().multiply(jurosMensalPercentual)
                .multiply(BigDecimal.valueOf(diasDeAtraso)).divide(TRES_MIL, 2, RoundingMode.HALF_UP));
        return new Encargos(diasDeAtraso, multa, juros);
    }
}

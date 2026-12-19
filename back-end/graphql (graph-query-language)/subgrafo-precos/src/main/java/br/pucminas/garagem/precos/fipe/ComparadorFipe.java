package br.pucminas.garagem.precos.fipe;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** RN05. */
public final class ComparadorFipe {

    private static final BigDecimal CEM = BigDecimal.valueOf(100);
    private static final BigDecimal MINIMO_DO_SELO = BigDecimal.valueOf(3);

    private ComparadorFipe() {
    }

    /** How far below the reference the price is, in %, with 2 decimal places. Negative when above. */
    public static double diferencaPercentual(BigDecimal preco, BigDecimal referencia) {
        return referencia.subtract(preco).multiply(CEM).divide(referencia, 2, RoundingMode.HALF_UP).doubleValue();
    }

    /** Compares without rounding: 2.999% does not earn the badge. */
    public static boolean abaixoDaFipe(BigDecimal preco, BigDecimal referencia) {
        return referencia.subtract(preco).multiply(CEM).compareTo(referencia.multiply(MINIMO_DO_SELO)) >= 0;
    }
}

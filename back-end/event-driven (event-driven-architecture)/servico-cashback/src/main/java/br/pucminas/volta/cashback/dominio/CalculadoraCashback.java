package br.pucminas.volta.cashback.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** RN04: {@code min(valor x percentual x multiplicador, teto)}, rounded to 2 places (HALF_UP) before the cap. */
public final class CalculadoraCashback {

    private static final BigDecimal CEM = new BigDecimal("100");

    private CalculadoraCashback() {
    }

    /** @param percentual percentage of the store: 6.00 means 6% */
    public static BigDecimal calcular(BigDecimal valor, BigDecimal percentual, BigDecimal multiplicador, BigDecimal teto) {
        BigDecimal bruto = valor.multiply(percentual).multiply(multiplicador)
                .divide(CEM, 2, RoundingMode.HALF_UP);
        return bruto.min(teto.setScale(2, RoundingMode.HALF_UP));
    }
}

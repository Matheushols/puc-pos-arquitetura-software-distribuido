package br.pucminas.trilha.repasses.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * RN15 and RN16 in BigDecimal, rounding only the final value to cents (section 17: 197,00 gives 132,38; Paulo's
 * 36.000 minutes of a fund of 119.760,00 over 1.200.000 give 3.592,80).
 */
public final class Calculo {

    public static final BigDecimal TAXA_DO_MEIO_DE_PAGAMENTO = new BigDecimal("0.04");
    public static final BigDecimal PARTE_DA_VENDA = new BigDecimal("0.70");
    public static final BigDecimal PARTE_DO_FUNDO = new BigDecimal("0.50");

    private Calculo() {
    }

    public static BigDecimal liquido(BigDecimal bruto) {
        return bruto.multiply(BigDecimal.ONE.subtract(TAXA_DO_MEIO_DE_PAGAMENTO));
    }

    /** RN15: 70% of the net value of a single sale. */
    public static BigDecimal repasseDaVenda(BigDecimal valorPago) {
        return centavos(liquido(valorPago).multiply(PARTE_DA_VENDA));
    }

    /** RN16: half of the net subscription revenue of the month. The 4% applies to the month's gross total. */
    public static BigDecimal fundo(BigDecimal receitaBrutaDeAssinaturas) {
        return centavos(liquido(receitaBrutaDeAssinaturas).multiply(PARTE_DO_FUNDO));
    }

    /** The instructor's share of the fund, in proportion to the minutes watched by subscribers (RN09 applied). */
    public static BigDecimal parteNoFundo(BigDecimal fundo, long minutosDoInstrutor, long minutosTotais) {
        if (minutosTotais <= 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        return fundo.multiply(BigDecimal.valueOf(minutosDoInstrutor))
                .divide(BigDecimal.valueOf(minutosTotais), 2, RoundingMode.HALF_UP);
    }

    public static BigDecimal centavos(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP);
    }
}

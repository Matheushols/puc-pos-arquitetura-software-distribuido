package br.pucminas.balcao.monolito;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Section 2.2: the rules hidden behind {@code TP_CONTROLE}, {@code FL_RECEITA} and {@code FL_FRACIONADO}, as the old
 * code applies them in 37 places. The new services never call this: they were characterized against its output.
 */
final class RegrasAntigas {

    private RegrasAntigas() {
    }

    static boolean vendeNoSite(String tpControle) {
        return !"C".equals(tpControle);
    }

    static boolean pagaNoSite(String tpControle) {
        return "N".equals(tpControle);
    }

    static boolean pedeReceita(String tpControle, String flReceita) {
        return !"N".equals(tpControle) || "S".equals(flReceita);
    }

    static BigDecimal precoDeVenda(BigDecimal vlPreco) {
        return vlPreco.setScale(2, RoundingMode.CEILING);
    }

    static int unidades(BigDecimal quantidade, String flFracionado, int qtPorCaixa) {
        BigDecimal fator = "S".equals(flFracionado) ? BigDecimal.valueOf(qtPorCaixa) : BigDecimal.ONE;
        return quantidade.multiply(fator).setScale(0, RoundingMode.HALF_UP).intValue();
    }

    /** The other way around: what to write in a stock column for a number of sale units. */
    static BigDecimal quantidade(int unidades, String flFracionado, int qtPorCaixa) {
        BigDecimal divisor = "S".equals(flFracionado) ? BigDecimal.valueOf(qtPorCaixa) : BigDecimal.ONE;
        return BigDecimal.valueOf(unidades).divide(divisor, 4, RoundingMode.HALF_UP);
    }
}

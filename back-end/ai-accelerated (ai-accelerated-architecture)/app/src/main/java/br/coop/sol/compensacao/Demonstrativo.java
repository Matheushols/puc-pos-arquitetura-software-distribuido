package br.coop.sol.compensacao;

import java.math.BigDecimal;
import java.time.YearMonth;

/** The month of a unit (RF08). A pending one has no values, because the distributor did not report the unit. */
public record Demonstrativo(String numeroUc, YearMonth mes, Situacao situacao, BigDecimal compensadoKwh,
                            BigDecimal valorPorKwh, BigDecimal economia, BigDecimal assinatura,
                            BigDecimal economiaLiquida, Cobranca cobranca) {

    public enum Situacao { CALCULADO, PENDENTE }

    public record Cobranca(String situacao, String idExterno, String pix) {
    }
}

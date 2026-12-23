package br.coop.sol.adesao;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/** A consumer unit, with the average consumption that sizes its quota (RN03). */
public record Unidade(String numeroUc, String distribuidora, BigDecimal consumoMedioKwh) {

    public static Unidade comHistorico(String numeroUc, String distribuidora, List<BigDecimal> ultimos12Meses) {
        BigDecimal total = ultimos12Meses.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Unidade(numeroUc, distribuidora,
                total.divide(BigDecimal.valueOf(ultimos12Meses.size()), 2, RoundingMode.HALF_UP));
    }
}

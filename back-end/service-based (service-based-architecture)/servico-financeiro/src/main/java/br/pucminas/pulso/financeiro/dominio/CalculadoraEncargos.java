package br.pucminas.pulso.financeiro.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * RN18: 2% late fee on the monthly value, plus 1% a month of interest proportional to the days late
 * (value x 0.01 x days / 30). Each part is rounded to cents on its own. Rates come from configuration (section 19).
 */
public class CalculadoraEncargos {

    private static final BigDecimal CEM = BigDecimal.valueOf(100);
    private static final BigDecimal DIAS_NO_MES = BigDecimal.valueOf(30);

    private final BigDecimal multaPercentual;
    private final BigDecimal jurosMensalPercentual;

    public CalculadoraEncargos(BigDecimal multaPercentual, BigDecimal jurosMensalPercentual) {
        this.multaPercentual = multaPercentual;
        this.jurosMensalPercentual = jurosMensalPercentual;
    }

    public Encargos calcular(BigDecimal valor, long diasDeAtraso) {
        if (diasDeAtraso <= 0) {
            return new Encargos(valor, dinheiro(BigDecimal.ZERO), dinheiro(BigDecimal.ZERO), 0);
        }
        return new Encargos(valor, multa(valor), juros(valor, diasDeAtraso), diasDeAtraso);
    }

    public BigDecimal multa(BigDecimal valor) {
        return dinheiro(valor.multiply(multaPercentual).divide(CEM));
    }

    public BigDecimal juros(BigDecimal valor, long dias) {
        BigDecimal taxa = jurosMensalPercentual.divide(CEM);
        return dinheiro(valor.multiply(taxa).multiply(BigDecimal.valueOf(dias)).divide(DIAS_NO_MES, 10, RoundingMode.HALF_UP));
    }

    private static BigDecimal dinheiro(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP);
    }
}

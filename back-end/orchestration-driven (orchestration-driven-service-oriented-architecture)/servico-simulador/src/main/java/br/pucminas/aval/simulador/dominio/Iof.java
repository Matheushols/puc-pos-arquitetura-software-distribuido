package br.pucminas.aval.simulador.dominio;

import br.pucminas.aval.api.simulador.Parcela;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * IOF of personal credit as the example uses it (RN09): 0.0082% a day on each amortisation, for the days between the
 * release and its due date (at most 365), plus a fixed 0.38% on the amount. Check the current law before real use.
 */
public final class Iof {

    static final BigDecimal ALIQUOTA_DIARIA = new BigDecimal("0.000082");
    static final BigDecimal ALIQUOTA_ADICIONAL = new BigDecimal("0.0038");
    static final int DIAS_MAXIMOS = 365;

    private Iof() {
    }

    public static BigDecimal total(BigDecimal valor, List<Parcela> cronograma) {
        return diario(cronograma).add(adicional(valor));
    }

    static BigDecimal diario(List<Parcela> cronograma) {
        return cronograma.stream()
                .map(p -> p.amortizacao().multiply(BigDecimal.valueOf(Math.min(p.dias(), DIAS_MAXIMOS))))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .multiply(ALIQUOTA_DIARIA)
                .setScale(2, RoundingMode.HALF_UP);
    }

    static BigDecimal adicional(BigDecimal valor) {
        return valor.multiply(ALIQUOTA_ADICIONAL).setScale(2, RoundingMode.HALF_UP);
    }
}

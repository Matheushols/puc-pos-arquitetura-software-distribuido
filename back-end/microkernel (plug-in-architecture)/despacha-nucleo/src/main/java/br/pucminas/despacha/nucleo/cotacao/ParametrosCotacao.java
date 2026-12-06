package br.pucminas.despacha.nucleo.cotacao;

import java.math.BigDecimal;
import java.time.Duration;

/** The core's numbers (section 19): quote validity, cubing factor, weight rounding and general limits. */
public record ParametrosCotacao(Duration validade, BigDecimal fatorCubagem, BigDecimal arredondamentoPesoKg,
                                BigDecimal pesoMaximoKg, int ladoMinimoCm, int ladoMaximoCm) {

    public static ParametrosCotacao padrao() {
        return new ParametrosCotacao(Duration.ofMinutes(30), new BigDecimal("6000"), new BigDecimal("0.5"),
                new BigDecimal("30"), 1, 100);
    }
}

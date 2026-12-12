package br.pucminas.navalha.modelo.entidades;

import java.math.BigDecimal;

/** RN07 and RN08: a cancellation is free, or it counts as a no-show and the deposit stays with the salon. */
public record ResultadoCancelamento(boolean gratuito, BigDecimal sinalRetido) {

    public static ResultadoCancelamento semCusto() {
        return new ResultadoCancelamento(true, BigDecimal.ZERO);
    }

    public static ResultadoCancelamento comFalta(BigDecimal sinal) {
        return new ResultadoCancelamento(false, sinal);
    }
}

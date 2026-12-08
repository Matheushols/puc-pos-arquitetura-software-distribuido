package br.pucminas.pulso.matriculas.negocio;

import java.math.BigDecimal;

/** RN05 result: what the student would pay to leave today. */
public record SimulacaoCancelamento(boolean dentroDaFidelidade, int mensalidadesRestantes, BigDecimal valorRestante,
                                    BigDecimal multa) {
}

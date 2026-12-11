package br.pucminas.aval.api.simulador;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One line of the instalment schedule (section 15.3). */
public record Parcela(int numero, LocalDate vencimento, int dias, BigDecimal valor, BigDecimal juros,
                      BigDecimal amortizacao, BigDecimal saldoDevedor) {
}

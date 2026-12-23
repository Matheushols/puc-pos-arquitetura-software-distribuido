package br.coop.sol.compensacao;

import java.math.BigDecimal;
import java.time.YearMonth;

/** One event per approved closing. */
public record CobrancaEmitida(String distribuidora, YearMonth mes, int cobrancas, BigDecimal total) {
}

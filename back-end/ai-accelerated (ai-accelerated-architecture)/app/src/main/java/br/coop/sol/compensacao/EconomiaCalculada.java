package br.coop.sol.compensacao;

import java.time.YearMonth;

/** One event per closing: a report has thousands of statements. */
public record EconomiaCalculada(String distribuidora, YearMonth mes, int demonstrativos, int pendentes) {
}

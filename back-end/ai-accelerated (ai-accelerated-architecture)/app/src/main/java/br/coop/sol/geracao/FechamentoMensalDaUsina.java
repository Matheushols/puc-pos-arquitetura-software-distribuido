package br.coop.sol.geracao;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.UUID;

/** The energy the plant injected in a month, final from here on. */
public record FechamentoMensalDaUsina(UUID usinaId, YearMonth mes, BigDecimal injetadaKwh) {
}

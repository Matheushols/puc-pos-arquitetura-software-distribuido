package br.coop.sol.geracao;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record GeracaoRegistrada(UUID usinaId, LocalDate dia, BigDecimal injetadaKwh) {
}

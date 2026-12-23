package br.coop.sol.rateio;

import java.math.BigDecimal;
import java.time.LocalDate;

/** RN02: a percentage of the energy injected by a plant, in force from a cycle on. */
public record Cota(String numeroUc, BigDecimal percentual, LocalDate vigenteDesde) {
}

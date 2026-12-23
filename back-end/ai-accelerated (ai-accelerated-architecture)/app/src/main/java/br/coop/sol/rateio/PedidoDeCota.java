package br.coop.sol.rateio;

import java.math.BigDecimal;

/** A unit that needs a quota, with the average consumption of its last 12 months. */
public record PedidoDeCota(String numeroUc, String distribuidora, BigDecimal consumoMedioKwh) {
}

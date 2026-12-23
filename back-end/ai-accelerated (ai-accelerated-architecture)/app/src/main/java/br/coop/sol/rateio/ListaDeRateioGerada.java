package br.coop.sol.rateio;

import java.time.YearMonth;
import java.util.UUID;

public record ListaDeRateioGerada(UUID usinaId, YearMonth ciclo, int unidades) {
}

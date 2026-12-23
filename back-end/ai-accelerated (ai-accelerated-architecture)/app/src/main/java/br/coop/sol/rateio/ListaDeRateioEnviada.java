package br.coop.sol.rateio;

import java.time.YearMonth;
import java.util.UUID;

/** From here on the cycle is closed for changes. Listeners read the content from {@link ListasDeRateio}. */
public record ListaDeRateioEnviada(UUID usinaId, YearMonth ciclo) {
}

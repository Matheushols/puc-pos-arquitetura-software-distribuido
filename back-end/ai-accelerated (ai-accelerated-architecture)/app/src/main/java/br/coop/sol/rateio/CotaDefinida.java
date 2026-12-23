package br.coop.sol.rateio;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.UUID;

public record CotaDefinida(UUID usinaId, String numeroUc, BigDecimal percentual, YearMonth vigenteDesde) {
}

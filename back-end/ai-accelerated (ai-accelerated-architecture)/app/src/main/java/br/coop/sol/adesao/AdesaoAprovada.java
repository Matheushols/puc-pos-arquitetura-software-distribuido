package br.coop.sol.adesao;

import java.time.YearMonth;
import java.util.UUID;

public record AdesaoAprovada(UUID assinanteId, UUID usinaId, YearMonth ativoDesde) {
}

package br.coop.sol.adesao;

import java.time.YearMonth;
import java.util.UUID;

public record SaidaSolicitada(UUID assinanteId, UUID usinaId, YearMonth primeiroCicloSemCota) {
}

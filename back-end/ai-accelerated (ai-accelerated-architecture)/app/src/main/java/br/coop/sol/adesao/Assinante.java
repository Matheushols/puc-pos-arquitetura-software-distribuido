package br.coop.sol.adesao;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record Assinante(UUID id, String nome, StatusAssinante status, UUID usinaId, LocalDate ativoDesde,
                        LocalDate saiEm, List<Unidade> unidades) {
}

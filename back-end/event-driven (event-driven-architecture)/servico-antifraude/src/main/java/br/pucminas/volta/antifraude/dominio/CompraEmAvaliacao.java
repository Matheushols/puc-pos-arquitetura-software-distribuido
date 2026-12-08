package br.pucminas.volta.antifraude.dominio;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CompraEmAvaliacao(UUID compraId, UUID usuarioId, BigDecimal valor, Instant compradaEm) {
}

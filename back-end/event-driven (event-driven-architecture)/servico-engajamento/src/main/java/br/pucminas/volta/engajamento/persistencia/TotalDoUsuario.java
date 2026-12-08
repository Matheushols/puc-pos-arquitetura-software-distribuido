package br.pucminas.volta.engajamento.persistencia;

import java.math.BigDecimal;
import java.util.UUID;

public record TotalDoUsuario(UUID usuarioId, BigDecimal total) {
}

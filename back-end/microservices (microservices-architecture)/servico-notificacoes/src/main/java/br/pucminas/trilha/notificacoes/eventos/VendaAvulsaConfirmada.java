package br.pucminas.trilha.notificacoes.eventos;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record VendaAvulsaConfirmada(UUID compraId, String alunoId, String cursoId, BigDecimal valor,
                                    Instant pagaEm) {
}

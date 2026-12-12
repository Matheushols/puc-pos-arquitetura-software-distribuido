package br.pucminas.trilha.repasses.eventos;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AssinaturaCobrada(UUID assinaturaId, UUID cobrancaId, String alunoId, BigDecimal valor,
                                Instant cobradaEm) {
}

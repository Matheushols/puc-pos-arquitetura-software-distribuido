package br.pucminas.trilha.notificacoes.eventos;

import java.math.BigDecimal;
import java.util.UUID;

public record Reembolsado(String alunoId, String origem, UUID referenciaId, String cursoId, BigDecimal valor) {
}

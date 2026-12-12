package br.pucminas.trilha.notificacoes.eventos;

import java.math.BigDecimal;

public record RepasseFechado(String instrutorId, String competencia, BigDecimal total) {
}

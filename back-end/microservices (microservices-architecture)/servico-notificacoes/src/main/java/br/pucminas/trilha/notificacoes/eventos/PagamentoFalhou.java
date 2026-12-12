package br.pucminas.trilha.notificacoes.eventos;

import java.util.UUID;

public record PagamentoFalhou(String alunoId, UUID cobrancaId, String origem, UUID referenciaId, int tentativa,
                              String motivo) {
}

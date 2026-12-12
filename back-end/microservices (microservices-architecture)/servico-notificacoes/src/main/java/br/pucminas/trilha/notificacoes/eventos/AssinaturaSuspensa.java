package br.pucminas.trilha.notificacoes.eventos;

import java.util.UUID;

public record AssinaturaSuspensa(UUID assinaturaId, String alunoId, String motivo) {
}

package br.pucminas.trilha.aprendizado.eventos;

import java.util.UUID;

public record AssinaturaSuspensa(UUID assinaturaId, String alunoId, String motivo) {
}

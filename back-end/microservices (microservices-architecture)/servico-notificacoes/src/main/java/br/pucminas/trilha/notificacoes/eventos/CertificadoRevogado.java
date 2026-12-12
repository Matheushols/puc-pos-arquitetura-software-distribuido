package br.pucminas.trilha.notificacoes.eventos;

import java.util.UUID;

public record CertificadoRevogado(UUID certificadoId, String codigo, String alunoId, String cursoId) {
}

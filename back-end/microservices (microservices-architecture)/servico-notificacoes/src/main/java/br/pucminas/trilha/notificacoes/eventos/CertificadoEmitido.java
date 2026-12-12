package br.pucminas.trilha.notificacoes.eventos;

import java.util.UUID;

public record CertificadoEmitido(UUID certificadoId, String codigo, String alunoId, String cursoId,
                                 String tituloCurso) {
}

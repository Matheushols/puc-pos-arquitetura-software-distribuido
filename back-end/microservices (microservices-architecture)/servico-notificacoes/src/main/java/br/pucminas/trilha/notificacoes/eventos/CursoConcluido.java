package br.pucminas.trilha.notificacoes.eventos;

import java.util.UUID;

public record CursoConcluido(UUID matriculaId, String alunoId, String nomeAluno, String cursoId, String tituloCurso) {
}

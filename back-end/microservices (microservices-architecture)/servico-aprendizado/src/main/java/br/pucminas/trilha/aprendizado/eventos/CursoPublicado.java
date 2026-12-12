package br.pucminas.trilha.aprendizado.eventos;

import java.util.List;

/** What Aprendizado reads of CursoPublicado: the lessons and their durations. */
public record CursoPublicado(String cursoId, int versao, String titulo, String instrutorNome, List<AulaDoCurso> aulas) {
}

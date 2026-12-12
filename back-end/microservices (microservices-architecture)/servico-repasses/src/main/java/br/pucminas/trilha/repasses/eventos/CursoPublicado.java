package br.pucminas.trilha.repasses.eventos;

/** Only who the instructor of the course is. */
public record CursoPublicado(String cursoId, String instrutorId, String titulo) {
}

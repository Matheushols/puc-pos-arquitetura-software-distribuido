package br.pucminas.trilha.aprendizado.eventos;

import java.util.List;

public record CursoAtualizado(String cursoId, int versao, String titulo, String instrutorNome, List<AulaDoCurso> aulas) {
}

package br.pucminas.trilha.avaliacoes.eventos;

import java.util.UUID;

public record ProgressoMarcado(UUID matriculaId, String alunoId, String cursoId, double percentual) {
}

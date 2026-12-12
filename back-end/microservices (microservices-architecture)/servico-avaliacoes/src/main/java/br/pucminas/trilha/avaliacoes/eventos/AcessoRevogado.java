package br.pucminas.trilha.avaliacoes.eventos;

import java.util.UUID;

public record AcessoRevogado(UUID matriculaId, String alunoId, String cursoId, String motivo) {
}

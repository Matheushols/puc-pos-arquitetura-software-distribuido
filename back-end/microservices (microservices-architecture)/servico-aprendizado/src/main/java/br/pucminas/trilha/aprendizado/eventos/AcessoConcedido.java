package br.pucminas.trilha.aprendizado.eventos;

import java.util.UUID;

public record AcessoConcedido(String alunoId, String origem, UUID referenciaId, String cursoId) {
}

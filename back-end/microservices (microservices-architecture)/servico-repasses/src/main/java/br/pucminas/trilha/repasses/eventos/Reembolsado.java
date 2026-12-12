package br.pucminas.trilha.repasses.eventos;

import java.util.UUID;

public record Reembolsado(String alunoId, String origem, UUID referenciaId, String cursoId) {
}

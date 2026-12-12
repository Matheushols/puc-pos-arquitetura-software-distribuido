package br.pucminas.trilha.aprendizado.eventos;

import java.util.UUID;

/** Only what the saga of section 9.4 needs here: which access to undo. */
public record Reembolsado(String alunoId, String origem, UUID referenciaId, String cursoId) {
}

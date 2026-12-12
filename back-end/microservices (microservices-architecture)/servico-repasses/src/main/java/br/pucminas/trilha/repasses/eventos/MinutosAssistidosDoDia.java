package br.pucminas.trilha.repasses.eventos;

import java.time.LocalDate;

public record MinutosAssistidosDoDia(String alunoId, String cursoId, LocalDate dia, int segundos, String origem) {
}

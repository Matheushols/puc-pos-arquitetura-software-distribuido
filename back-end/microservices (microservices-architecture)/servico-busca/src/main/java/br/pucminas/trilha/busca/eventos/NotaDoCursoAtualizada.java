package br.pucminas.trilha.busca.eventos;

import java.math.BigDecimal;

public record NotaDoCursoAtualizada(String cursoId, BigDecimal nota, int totalAvaliacoes, boolean novo) {
}

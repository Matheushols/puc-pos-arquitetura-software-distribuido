package br.pucminas.trilha.busca.dominio;

import java.math.BigDecimal;

/** One line of the search page; nota is null while the course is "novo" (RN14). */
public record CursoEncontrado(String cursoId, String titulo, String descricao, String categoria, String nivel,
                              BigDecimal precoAvulso, Integer duracaoHoras, BigDecimal nota, int totalAvaliacoes,
                              boolean novo) {
}

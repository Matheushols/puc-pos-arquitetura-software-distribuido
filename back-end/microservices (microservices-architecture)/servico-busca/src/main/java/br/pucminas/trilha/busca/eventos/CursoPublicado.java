package br.pucminas.trilha.busca.eventos;

import java.math.BigDecimal;

/** What the index keeps of a published course (section 9.2). */
public record CursoPublicado(String cursoId, int versao, String titulo, String descricao, String categoria,
                             String nivel, BigDecimal precoAvulso, int duracaoTotalSegundos) {
}

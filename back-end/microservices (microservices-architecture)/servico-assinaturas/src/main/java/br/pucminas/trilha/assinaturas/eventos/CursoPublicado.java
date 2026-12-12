package br.pucminas.trilha.assinaturas.eventos;

import java.math.BigDecimal;

/** Only what Assinaturas reads of CursoPublicado and CursoAtualizado: the price of the single purchase (RN04). */
public record CursoPublicado(String cursoId, int versao, String titulo, BigDecimal precoAvulso) {
}

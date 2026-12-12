package br.pucminas.trilha.assinaturas.eventos;

import java.math.BigDecimal;

public record CursoAtualizado(String cursoId, int versao, String titulo, BigDecimal precoAvulso) {
}

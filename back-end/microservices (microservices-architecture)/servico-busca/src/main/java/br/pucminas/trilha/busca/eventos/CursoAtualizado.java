package br.pucminas.trilha.busca.eventos;

import java.math.BigDecimal;

public record CursoAtualizado(String cursoId, int versao, String titulo, String descricao, String categoria,
                             String nivel, BigDecimal precoAvulso, int duracaoTotalSegundos) {
}

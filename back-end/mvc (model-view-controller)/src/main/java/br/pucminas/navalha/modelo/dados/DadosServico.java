package br.pucminas.navalha.modelo.dados;

import java.math.BigDecimal;

/** RF02. */
public record DadosServico(String nome, int duracaoMin, BigDecimal preco, boolean ativo) {
}

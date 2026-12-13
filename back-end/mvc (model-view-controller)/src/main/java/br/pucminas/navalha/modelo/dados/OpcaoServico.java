package br.pucminas.navalha.modelo.dados;

import java.math.BigDecimal;

public record OpcaoServico(long id, String nome, int duracaoMin, BigDecimal preco) {
}

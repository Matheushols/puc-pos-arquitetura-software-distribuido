package br.pucminas.navalha.modelo.dados;

import java.math.BigDecimal;

public record ServicoCadastrado(long id, String nome, int duracaoMin, BigDecimal preco, boolean ativo) {
}

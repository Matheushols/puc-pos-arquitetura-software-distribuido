package br.pucminas.rango.business.comando;

import java.math.BigDecimal;

public record NovoItemCardapio(String nome, String descricao, String categoria, BigDecimal preco) {
}

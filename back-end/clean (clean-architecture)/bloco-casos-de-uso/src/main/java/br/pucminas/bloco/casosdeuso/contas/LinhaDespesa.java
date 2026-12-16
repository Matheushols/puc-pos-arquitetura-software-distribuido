package br.pucminas.bloco.casosdeuso.contas;

import br.pucminas.bloco.entidades.Categoria;
import br.pucminas.bloco.entidades.Dinheiro;

public record LinhaDespesa(Categoria categoria, String descricao, Dinheiro valor) {
}
